package com.example.ui.components

import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.ui.res.stringResource
import com.example.R
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.audio.VoicePlaybackState
import com.example.audio.formatAudioDuration
import com.example.data.model.Message
import com.example.data.model.UserProfile
import com.example.ui.components.rememberDecodedImageRequest
import com.example.ui.theme.SatElectricBlue
import com.example.ui.theme.SatElectricBlueLight
import com.example.ui.theme.SatIncomingBubbleDark
import com.example.ui.theme.SatIncomingBubbleLight
import com.example.ui.theme.SatNavyBorder
import com.example.ui.theme.SatOutgoingBubble
import com.example.ui.theme.SatSlate400
import com.example.ui.theme.SatTeal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Reusable MessageBubble Composable that renders distinct UI styles for
 * incoming and outgoing messages, featuring rich media attachments (images & files),
 * quoted replies, real-time emoji reactions, WhatsApp-style floating reaction bar,
 * and context actions.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun MessageBubble(
    message: Message,
    isOutgoing: Boolean,
    isGroup: Boolean = false,
    currentUserId: String = "",
    registeredUsers: List<UserProfile> = emptyList(),
    onReply: () -> Unit = {},
    onCopy: () -> Unit = {},
    onEdit: () -> Unit = {},
    onDelete: () -> Unit = {},
    onReport: () -> Unit = {},
    onReact: (String) -> Unit = {},
    onImageClick: ((String) -> Unit)? = null,
    onVideoClick: ((String) -> Unit)? = null,
    onFileClick: ((Message) -> Unit)? = null,
    audioPlaybackState: VoicePlaybackState = VoicePlaybackState(),
    onToggleAudioPlay: ((Message) -> Unit)? = null,
    onSeekAudio: ((Message, Int) -> Unit)? = null,
    highlightQuery: String = "",
    isSearchHighlighted: Boolean = false,
    outgoingBubbleColor: Color? = null,
    outgoingTextColor: Color? = null,
    incomingBubbleColor: Color? = null,
    incomingTextColor: Color? = null,
    onVotePoll: ((Int) -> Unit)? = null,
    onClosePoll: (() -> Unit)? = null,
    translationState: MessageTranslationUiState? = null,
    preferredLanguageName: String = "English",
    onTranslate: (() -> Unit)? = null,
    onToggleShowOriginal: (() -> Unit)? = null,
    onShowMessageInfo: (() -> Unit)? = null,
    onPin: (() -> Unit)? = null,
    isPinnedMessage: Boolean = false,
    readReceiptsEnabled: Boolean = true,
    voiceTranscriptState: VoiceTranscriptUiState? = null,
    onTranscribeAudio: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showActionMenu by remember { mutableStateOf(false) }
    var showExtendedEmojiDialog by remember { mutableStateOf(false) }
    var showReactionDetailsDialog by remember { mutableStateOf(false) }

    val isDark = isSystemInDarkTheme() || MaterialTheme.colorScheme.background.value == 0xFF070F1EUL

    val quickEmojis = remember {
        listOf("👍", "❤️", "😂", "😮", "😢", "🙏", "🔥", "🎉", "👏", "🚀")
    }
    val extendedEmojis = remember {
        listOf(
            "👍", "❤️", "😂", "😮", "😢", "🙏", "🔥", "🎉",
            "👏", "🚀", "✨", "💯", "👀", "💪", "🤝", "💡",
            "🎯", "🙌", "🤩", "🥳", "😎", "🤔", "🫡", "💥"
        )
    }

    val isBorderlessSticker = message.type == "sticker" && !message.deleted && !message.attachmentUrl.isNullOrBlank()

    // Outgoing vs Incoming Color Scheme
    val bubbleColor = when {
        isBorderlessSticker -> Color.Transparent
        isOutgoing -> outgoingBubbleColor ?: SatOutgoingBubble
        incomingBubbleColor != null -> incomingBubbleColor
        isDark -> SatIncomingBubbleDark
        else -> SatIncomingBubbleLight
    }

    val textColor = when {
        isBorderlessSticker -> MaterialTheme.colorScheme.onSurface
        isOutgoing -> outgoingTextColor ?: Color.White
        incomingTextColor != null -> incomingTextColor
        else -> MaterialTheme.colorScheme.onSurface
    }

    val isOutgoingLightInkSurface = isOutgoing && textColor.luminance() < 0.5f

    val secondaryTextColor = when {
        isBorderlessSticker -> MaterialTheme.colorScheme.onSurfaceVariant
        isOutgoing -> textColor.copy(alpha = 0.75f)
        incomingTextColor != null -> textColor.copy(alpha = 0.72f)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    // Asymmetric Corner Geometry
    val bubbleShape = if (isOutgoing) {
        RoundedCornerShape(topStart = 16.dp, topEnd = 4.dp, bottomStart = 16.dp, bottomEnd = 16.dp)
    } else {
        RoundedCornerShape(topStart = 4.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 16.dp)
    }

    val searchPulseAlpha = if (isSearchHighlighted) {
        val pulseTransition = rememberInfiniteTransition(label = "search_highlight_pulse")
        pulseTransition.animateFloat(
            initialValue = 0.55f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 700, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "search_highlight_alpha"
        ).value
    } else {
        0f
    }

    // Border: Highlighted search match or subtle delineation for incoming bubbles in dark theme
    val bubbleBorder = when {
        isSearchHighlighted -> BorderStroke(2.dp, SatTeal.copy(alpha = searchPulseAlpha))
        isBorderlessSticker -> null
        !isOutgoing && isDark -> BorderStroke(0.5.dp, SatNavyBorder.copy(alpha = 0.6f))
        !isOutgoing && incomingBubbleColor != null && incomingBubbleColor.luminance() > 0.9f ->
            BorderStroke(0.5.dp, Color(0xFF101828).copy(alpha = 0.12f))
        else -> null
    }

    val alignment = if (isOutgoing) Alignment.CenterEnd else Alignment.CenterStart

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = alignment
    ) {
        val bubbleMaxWidth = responsiveBubbleMaxWidth(maxWidth)
        Box {
            Card(
                colors = CardDefaults.cardColors(containerColor = bubbleColor),
                shape = bubbleShape,
                border = bubbleBorder,
                elevation = CardDefaults.cardElevation(
                    defaultElevation = if (isBorderlessSticker) 0.dp else if (isOutgoing) 1.5.dp else 0.5.dp
                ),
                modifier = Modifier
                    .widthIn(min = 80.dp, max = bubbleMaxWidth)
                    .combinedClickable(
                        onClick = {},
                        onLongClick = { showActionMenu = true }
                    )
                    .testTag("chat_bubble_${message.id}")
            ) {
                Column(
                    modifier = Modifier
                        .animateContentSize(
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                        .padding(
                            start = if (isBorderlessSticker) 4.dp else 12.dp,
                            end = if (isBorderlessSticker) 4.dp else 12.dp,
                            top = if (isBorderlessSticker) 4.dp else 8.dp,
                            bottom = if (isBorderlessSticker) 4.dp else 6.dp
                        )
                ) {
                    // Group Chat Sender Attribution for Incoming Messages
                    if (isGroup && !isOutgoing) {
                        val senderUser = registeredUsers.firstOrNull { it.userId == message.senderId }
                        val senderDisplayName = message.senderName.takeIf { it.isNotBlank() }
                            ?: senderUser?.username
                            ?: "Colleague"

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(bottom = 4.dp)
                        ) {
                            Text(
                                text = senderDisplayName,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isDark) SatTeal else SatElectricBlue,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            senderUser?.usernameHandle?.let { handle ->
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = handle,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    color = secondaryTextColor.copy(alpha = 0.6f)
                                )
                            }
                        }
                    }

                    // Quoted Reply Snippet
                    if (!message.replyToText.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isOutgoing) {
                                textColor.copy(alpha = 0.14f)
                            } else {
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp)
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                                Box(
                                    modifier = Modifier
                                        .width(3.5.dp)
                                        .height(32.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(if (isOutgoing) textColor else SatElectricBlue)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = message.replyToSender.takeIf { !it.isNullOrBlank() } ?: "Colleague",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isOutgoing) textColor else SatElectricBlueLight,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = buildSearchHighlightedText(
                                            source = message.replyToText,
                                            query = highlightQuery,
                                            highlightBackground = Color(0xFFFFD54F).copy(alpha = 0.85f),
                                            highlightTextColor = Color.Black
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isOutgoing) textColor.copy(alpha = 0.85f) else textColor.copy(alpha = 0.8f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Rich Media: Sticker (borderless animated die-cut artwork)
                    if (isBorderlessSticker) {
                        val stickerUrl = message.attachmentUrl!!
                        val stickerRequest = rememberDecodedImageRequest(stickerUrl, crossfade = false)
                        val entryScale = remember(message.id) { Animatable(0.82f) }
                        val entryTilt = remember(message.id) { Animatable(-5f) }
                        val tapBounceScale = remember(message.id) { Animatable(1f) }
                        val sparkleProgress = remember(message.id) { Animatable(0f) }
                        var burstTrigger by remember(message.id) { mutableIntStateOf(0) }

                        LaunchedEffect(message.id) {
                            entryScale.animateTo(
                                targetValue = 1f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                        }
                        LaunchedEffect(message.id) {
                            entryTilt.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessLow
                                )
                            )
                        }
                        LaunchedEffect(burstTrigger) {
                            if (burstTrigger > 0) {
                                tapBounceScale.animateTo(1.18f, animationSpec = tween(durationMillis = 85))
                                tapBounceScale.animateTo(
                                    targetValue = 1f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    )
                                )
                            }
                        }
                        LaunchedEffect(burstTrigger) {
                            if (burstTrigger > 0) {
                                sparkleProgress.snapTo(0f)
                                sparkleProgress.animateTo(
                                    targetValue = 1f,
                                    animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
                                )
                            }
                        }

                        val stickerIdleTransition = rememberInfiniteTransition(label = "sticker_idle_${message.id}")
                        val floatOffsetDp by stickerIdleTransition.animateFloat(
                            initialValue = -2.5f,
                            targetValue = 2.5f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
                                repeatMode = RepeatMode.Reverse
                            ),
                            label = "sticker_float_y"
                        )
                        val breatheScale by stickerIdleTransition.animateFloat(
                            initialValue = 0.985f,
                            targetValue = 1.022f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
                                repeatMode = RepeatMode.Reverse
                            ),
                            label = "sticker_breathe"
                        )
                        val gentleTilt by stickerIdleTransition.animateFloat(
                            initialValue = -1.4f,
                            targetValue = 1.4f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
                                repeatMode = RepeatMode.Reverse
                            ),
                            label = "sticker_tilt"
                        )

                        Box(
                            modifier = Modifier
                                .size(156.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .combinedClickable(
                                    onClick = {
                                        burstTrigger++
                                        onImageClick?.invoke(stickerUrl)
                                    },
                                    onLongClick = { showActionMenu = true }
                                )
                                .testTag("sticker_attachment_${message.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            AsyncImage(
                                model = stickerRequest ?: stickerUrl,
                                contentDescription = message.fileName?.takeIf { it.isNotBlank() } ?: "Sticker",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .size(152.dp)
                                    .graphicsLayer {
                                        val combinedScale = entryScale.value * breatheScale * tapBounceScale.value
                                        scaleX = combinedScale
                                        scaleY = combinedScale
                                        translationY = floatOffsetDp.dp.toPx()
                                        rotationZ = entryTilt.value + gentleTilt
                                    }
                            )

                            val burst = sparkleProgress.value
                            if (burst > 0f && burst < 0.99f) {
                                Canvas(modifier = Modifier.size(152.dp)) {
                                    val center = Offset(size.width / 2f, size.height / 2f)
                                    val ringRadius = size.minDimension * (0.28f + burst * 0.24f)
                                    val burstAlpha = (1f - burst).coerceIn(0f, 1f)
                                    drawCircle(
                                        color = SatTeal.copy(alpha = burstAlpha * 0.55f),
                                        radius = ringRadius,
                                        center = center,
                                        style = Stroke(width = 3.dp.toPx())
                                    )
                                    val sparkleColors = listOf(
                                        Color(0xFFFFD54F),
                                        SatElectricBlue,
                                        SatTeal
                                    )
                                    for (i in 0 until 6) {
                                        val angle = (i * 60.0) * PI / 180.0
                                        val dist = size.minDimension * (0.18f + burst * 0.30f)
                                        val px = center.x + (cos(angle) * dist).toFloat()
                                        val py = center.y + (sin(angle) * dist).toFloat()
                                        drawCircle(
                                            color = sparkleColors[i % sparkleColors.size].copy(alpha = burstAlpha),
                                            radius = (5.dp.toPx() * (1f - burst * 0.4f)),
                                            center = Offset(px, py)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Rich Media: Animated GIF
                    if (message.type == "gif" && !message.deleted && !message.attachmentUrl.isNullOrBlank()) {
                        val gifUrl = message.attachmentUrl
                        Box(
                            modifier = Modifier
                                .widthIn(min = 190.dp, max = 270.dp)
                                .fillMaxWidth()
                                .padding(bottom = 6.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF0A2540))
                                .combinedClickable(
                                    onClick = { onImageClick?.invoke(gifUrl) },
                                    onLongClick = { showActionMenu = true }
                                )
                                .testTag("gif_attachment_${message.id}")
                        ) {
                            val gifRequest = rememberDecodedImageRequest(gifUrl, crossfade = false)
                            AsyncImage(
                                model = gifRequest ?: gifUrl,
                                contentDescription = message.fileName?.takeIf { it.isNotBlank() } ?: "Animated GIF",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(176.dp)
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color.Black.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(8.dp)
                            ) {
                                Text(
                                    text = "GIF",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SatTeal,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    // Rich Media: Image Attachment
                    if (message.type == "image" && !message.attachmentUrl.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isOutgoing) Color.Black.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { onImageClick?.invoke(message.attachmentUrl) }
                        ) {
                            val attachmentImageRequest = rememberDecodedImageRequest(message.attachmentUrl)
                            AsyncImage(
                                model = attachmentImageRequest ?: message.attachmentUrl,
                                contentDescription = "Shared photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp)
                            )
                        }
                    }

                    // Rich Media: Video Clip Attachment
                    if (message.type == "video" && !message.attachmentUrl.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isOutgoing) {
                                Color.Black.copy(alpha = 0.28f)
                            } else {
                                Color(0xFF0A2540)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp)
                                .clickable { onVideoClick?.invoke(message.attachmentUrl) }
                                .testTag("video_attachment_${message.id}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(156.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(12.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = SatElectricBlue,
                                        modifier = Modifier.size(50.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.PlayArrow,
                                                contentDescription = "Play shared video",
                                                tint = Color.White,
                                                modifier = Modifier.size(30.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.Videocam,
                                            contentDescription = null,
                                            tint = SatTeal,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = message.fileName?.takeIf { it.isNotBlank() } ?: "Video Clip • Tap to Play",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    message.fileSize?.takeIf { it > 0 }?.let { size ->
                                        Text(
                                            text = formatBubbleFileSize(size),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.75f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Rich Media: Document Attachment
                    if (message.type == "file") {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isOutgoing) {
                                Color.White.copy(alpha = 0.18f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp)
                                .clickable {
                                    if (onFileClick != null) {
                                        onFileClick(message)
                                    } else {
                                        Toast.makeText(
                                            context,
                                            "Document: ${message.fileName ?: message.text}",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (isOutgoing) Color.White.copy(alpha = 0.25f) else SatElectricBlue.copy(alpha = 0.15f),
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.InsertDriveFile,
                                            contentDescription = "Document attachment",
                                            tint = if (isOutgoing) Color.White else SatElectricBlue,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    val resolvedDocTitle = message.fileName ?: if (message.text.isNotBlank()) message.text else "Document"
                                    Text(
                                        text = buildSearchHighlightedText(
                                            source = resolvedDocTitle,
                                            query = highlightQuery,
                                            highlightBackground = Color(0xFFFFD54F).copy(alpha = 0.85f),
                                            highlightTextColor = Color.Black
                                        ),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = textColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val sizeLabel = message.fileSize?.let { formatBubbleFileSize(it) } ?: "File Document"
                                    Text(
                                        text = sizeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 11.sp,
                                        color = secondaryTextColor
                                    )
                                }
                            }
                        }
                    }

                    // Rich Media: Voice / Audio Clip
                    if (message.type == "audio" && !message.deleted) {
                        val isActiveClip = audioPlaybackState.activeMessageId == message.id
                        val isClipPlaying = isActiveClip && audioPlaybackState.isPlaying
                        val totalMs = when {
                            isActiveClip && audioPlaybackState.durationMs > 0 -> audioPlaybackState.durationMs
                            (message.durationSeconds ?: 0) > 0 -> message.durationSeconds!! * 1000
                            else -> 0
                        }
                        val currentMs = if (isActiveClip) audioPlaybackState.currentPositionMs.coerceIn(0, totalMs.coerceAtLeast(1)) else 0
                        val progress = if (totalMs > 0) (currentMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) else 0f
                        val displaySeconds = if (isActiveClip && (isClipPlaying || currentMs > 0)) {
                            currentMs / 1000
                        } else {
                            message.durationSeconds ?: (totalMs / 1000)
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isOutgoing) {
                                Color.White.copy(alpha = 0.16f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 4.dp)
                                .semantics(mergeDescendants = true) {}
                                .testTag("audio_player_${message.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .clickable(enabled = !message.attachmentUrl.isNullOrBlank()) {
                                            if (onToggleAudioPlay != null) {
                                                onToggleAudioPlay(message)
                                            } else {
                                                Toast.makeText(
                                                    context,
                                                    "Audio playback unavailable in this view.",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }
                                        .testTag("audio_play_button_${message.id}")
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (isOutgoing) Color.White else SatElectricBlue,
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = if (isClipPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                                contentDescription = if (isClipPlaying) "Pause voice message" else "Play voice message",
                                                tint = if (isOutgoing) SatElectricBlue else Color.White,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Slider(
                                        value = progress,
                                        onValueChange = { fraction ->
                                            if (isActiveClip && totalMs > 0 && onSeekAudio != null) {
                                                onSeekAudio(message, (fraction * totalMs).toInt())
                                            }
                                        },
                                        enabled = isActiveClip && totalMs > 0 && onSeekAudio != null,
                                        colors = SliderDefaults.colors(
                                            thumbColor = if (isOutgoing) Color.White else SatElectricBlue,
                                            activeTrackColor = if (isOutgoing) Color.White else SatElectricBlue,
                                            inactiveTrackColor = if (isOutgoing) Color.White.copy(alpha = 0.35f) else SatSlate400.copy(alpha = 0.35f),
                                            disabledThumbColor = if (isOutgoing) Color.White.copy(alpha = 0.9f) else SatElectricBlue,
                                            disabledActiveTrackColor = if (isOutgoing) Color.White else SatElectricBlue,
                                            disabledInactiveTrackColor = if (isOutgoing) Color.White.copy(alpha = 0.35f) else SatSlate400.copy(alpha = 0.35f)
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(24.dp)
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (isActiveClip && totalMs > 0) {
                                                "${formatAudioDuration(displaySeconds)} / ${formatAudioDuration(totalMs / 1000)}"
                                            } else {
                                                formatAudioDuration(displaySeconds)
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 11.sp,
                                            color = secondaryTextColor
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = if (isClipPlaying) Icons.Default.GraphicEq else Icons.Default.Mic,
                                                contentDescription = null,
                                                tint = secondaryTextColor,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text(
                                                text = "Voice",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontSize = 10.sp,
                                                color = secondaryTextColor
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Voice Message AI Transcription Control / Result
                        if (!message.attachmentUrl.isNullOrBlank() && onTranscribeAudio != null) {
                            when (voiceTranscriptState) {
                                null -> {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .padding(top = 2.dp, bottom = 2.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .minimumInteractiveComponentSize()
                                            .clickable { onTranscribeAudio() }
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                            .testTag("transcribe_audio_${message.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AutoAwesome,
                                            contentDescription = stringResource(R.string.voice_transcribe_action),
                                            tint = if (isOutgoing) Color.White.copy(alpha = 0.9f) else SatElectricBlue,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = stringResource(R.string.voice_transcribe_action),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isOutgoing) Color.White.copy(alpha = 0.9f) else SatElectricBlue
                                        )
                                    }
                                }

                                is VoiceTranscriptUiState.Loading -> {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            strokeWidth = 1.5.dp,
                                            color = if (isOutgoing) Color.White else SatElectricBlue,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.voice_transcribing),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = secondaryTextColor
                                        )
                                    }
                                }

                                is VoiceTranscriptUiState.Ready -> {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isOutgoing) Color.Black.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 4.dp, bottom = 2.dp)
                                            .testTag("voice_transcript_${message.id}")
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                                            Text(
                                                text = stringResource(R.string.voice_transcript_label),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isOutgoing) Color.White.copy(alpha = 0.8f) else SatTeal
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = voiceTranscriptState.transcript,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = textColor
                                            )
                                        }
                                    }
                                }

                                is VoiceTranscriptUiState.Error -> {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                            .minimumInteractiveComponentSize()
                                            .clickable { onTranscribeAudio() }
                                            .testTag("voice_transcript_retry_${message.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = "Retry transcription",
                                            tint = secondaryTextColor,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = voiceTranscriptState.message,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = secondaryTextColor
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Rich Media: Poll Card
                    if (message.type == "poll" && !message.deleted) {
                        PollCardContent(
                            message = message,
                            currentUserId = currentUserId,
                            isOutgoing = isOutgoing,
                            textColor = textColor,
                            secondaryTextColor = secondaryTextColor,
                            questionText = buildSearchHighlightedText(
                                source = message.pollQuestion?.takeIf { it.isNotBlank() } ?: message.text,
                                query = highlightQuery,
                                highlightBackground = Color(0xFFFFD54F).copy(alpha = 0.9f),
                                highlightTextColor = Color.Black
                            ),
                            optionTextBuilder = { option ->
                                buildSearchHighlightedText(
                                    source = option,
                                    query = highlightQuery,
                                    highlightBackground = Color(0xFFFFD54F).copy(alpha = 0.9f),
                                    highlightTextColor = Color.Black
                                )
                            },
                            onVoteOption = { index -> onVotePoll?.invoke(index) },
                            onClosePoll = { onClosePoll?.invoke() }
                        )
                    }

                    // Message Body Text (Or Deleted Tombstone)
                    if (message.deleted) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Block,
                                contentDescription = null,
                                tint = SatSlate400,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "This message was deleted",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SatSlate400,
                                fontStyle = FontStyle.Italic
                            )
                        }
                    } else if (message.type != "poll" &&
                        message.text.isNotBlank() &&
                        (message.type != "file" || message.fileName != message.text) &&
                        (message.type != "audio" || message.text != "Voice message")
                    ) {
                        Text(
                            text = buildSearchHighlightedText(
                                source = message.text,
                                query = highlightQuery,
                                highlightBackground = Color(0xFFFFD54F).copy(alpha = 0.9f),
                                highlightTextColor = Color.Black
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = textColor
                        )
                    }

                    if (!message.deleted && message.type != "poll" && translationState != null) {
                        MessageTranslationInlineBlock(
                            messageId = message.id,
                            state = translationState,
                            isOutgoing = isOutgoing,
                            textColor = textColor,
                            secondaryTextColor = secondaryTextColor,
                            onToggleShowOriginal = { onToggleShowOriginal?.invoke() },
                            onRetry = { onTranslate?.invoke() }
                        )
                    }

                    Spacer(modifier = Modifier.height(if (isBorderlessSticker) 4.dp else 2.dp))

                    // Message Timestamp & Delivery Indicator Row
                    if (isBorderlessSticker) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF0A2540).copy(alpha = 0.72f),
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (message.edited && !message.deleted) {
                                    Text(
                                        text = "Edited • ",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 10.sp,
                                        fontStyle = FontStyle.Italic,
                                        color = Color.White.copy(alpha = 0.85f),
                                        modifier = Modifier.testTag("message_edited_badge_${message.id}")
                                    )
                                }
                                Text(
                                    text = formatBubbleTime(message.createdAt?.toDate()),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    color = Color.White.copy(alpha = 0.9f)
                                )
                                if (isOutgoing) {
                                    val showReceiptRead = isGroup || readReceiptsEnabled
                                    val rawStatus = message.resolvedDeliveryStatus()
                                    val resolvedStatus = if (!showReceiptRead && rawStatus == "read") "delivered" else rawStatus
                                    val isSeenByOthers = showReceiptRead && rawStatus == "read"
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .then(
                                                if (onShowMessageInfo != null) {
                                                    Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .clickable { onShowMessageInfo() }
                                                } else Modifier
                                            )
                                            .testTag("message_ticks_${message.id}")
                                    ) {
                                        MessageStatusIndicator(
                                            status = resolvedStatus,
                                            isOutgoing = true,
                                            isRead = isSeenByOthers
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.align(Alignment.End),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (message.edited && !message.deleted) {
                                Text(
                                    text = "Edited • ",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    fontStyle = FontStyle.Italic,
                                    color = secondaryTextColor,
                                    modifier = Modifier.testTag("message_edited_badge_${message.id}")
                                )
                            }
                            Text(
                                text = formatBubbleTime(message.createdAt?.toDate()),
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                color = secondaryTextColor
                            )
                            if (isOutgoing) {
                                val showReceiptRead = isGroup || readReceiptsEnabled
                                val rawStatus = message.resolvedDeliveryStatus()
                                val resolvedStatus = if (!showReceiptRead && rawStatus == "read") "delivered" else rawStatus
                                val isSeenByOthers = showReceiptRead && rawStatus == "read"
                                Spacer(modifier = Modifier.width(2.dp))
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .then(
                                            if (onShowMessageInfo != null) {
                                                Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .clickable { onShowMessageInfo() }
                                            } else Modifier
                                        )
                                        .testTag("message_ticks_${message.id}")
                                ) {
                                    MessageStatusIndicator(
                                        status = resolvedStatus,
                                        isOutgoing = true,
                                        isRead = isSeenByOthers,
                                        outgoingContentColor = if (isOutgoingLightInkSurface) textColor else Color.White
                                    )
                                }
                            }
                        }
                    }

                    // Real-Time Emoji Reaction Chips
                    val groupedReactions = remember(message.reactions) { message.getReactionsGrouped() }
                    if (groupedReactions.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateContentSize(
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                        ) {
                            groupedReactions.forEach { (emoji, uids) ->
                                val hasReacted = uids.contains(currentUserId)
                                val chipScale = remember(emoji) { Animatable(1f) }
                                var initialized by remember(emoji) { mutableStateOf(false) }
                                LaunchedEffect(hasReacted, uids.size) {
                                    if (!initialized) {
                                        initialized = true
                                    } else {
                                        chipScale.animateTo(1.14f, animationSpec = tween(durationMillis = 85))
                                        chipScale.animateTo(
                                            targetValue = 1f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = Spring.StiffnessMedium
                                            )
                                        )
                                    }
                                }
                                val targetChipBg = if (hasReacted) {
                                    SatElectricBlue.copy(alpha = 0.35f)
                                } else if (isOutgoing) {
                                    textColor.copy(alpha = 0.14f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                }
                                val chipBg by animateColorAsState(
                                    targetValue = targetChipBg,
                                    animationSpec = tween(durationMillis = 200),
                                    label = "reaction_chip_bg_${message.id}_$emoji"
                                )
                                val chipBorder by animateColorAsState(
                                    targetValue = if (hasReacted) SatElectricBlue else Color.Transparent,
                                    animationSpec = tween(durationMillis = 200),
                                    label = "reaction_chip_border_${message.id}_$emoji"
                                )

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = chipBg,
                                    border = BorderStroke(1.dp, chipBorder),
                                    modifier = Modifier
                                        .graphicsLayer {
                                            scaleX = chipScale.value
                                            scaleY = chipScale.value
                                        }
                                        .clip(RoundedCornerShape(12.dp))
                                        .combinedClickable(
                                            onClick = { onReact(emoji) },
                                            onLongClick = {
                                                val names = uids.map { uid ->
                                                    if (uid == currentUserId) "You"
                                                    else registeredUsers.firstOrNull { it.userId == uid }?.username ?: "User_${uid.take(4)}"
                                                }.joinToString(", ")
                                                Toast.makeText(context, "$emoji by $names", Toast.LENGTH_SHORT).show()
                                            }
                                        )
                                        .testTag("reaction_badge_${message.id}_$emoji")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(text = emoji, fontSize = 12.sp)
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = "${uids.size}",
                                            fontSize = 11.sp,
                                            fontWeight = if (hasReacted) FontWeight.Bold else FontWeight.Medium,
                                            color = if (hasReacted) SatElectricBlue else textColor
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Context Action Menu with Floating WhatsApp-style Reaction Bar
            DropdownMenu(
                expanded = showActionMenu,
                onDismissRequest = { showActionMenu = false }
            ) {
                // Floating Quick Reaction Bar
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag("quick_reactions_bar_${message.id}")
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        quickEmojis.forEach { emoji ->
                            val isSelected = message.hasUserReacted(currentUserId, emoji)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) SatElectricBlue.copy(alpha = 0.25f) else Color.Transparent)
                                    .border(
                                        width = if (isSelected) 1.5.dp else 0.dp,
                                        color = if (isSelected) SatElectricBlue else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        onReact(emoji)
                                        showActionMenu = false
                                    }
                                    .testTag("quick_react_${message.id}_$emoji")
                            ) {
                                Text(text = emoji, fontSize = 18.sp)
                            }
                        }

                        // More Emojis Button (+)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .clickable {
                                    showActionMenu = false
                                    showExtendedEmojiDialog = true
                                }
                                .testTag("more_reactions_${message.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "More emojis",
                                tint = SatElectricBlue,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                if (message.reactions.isNotEmpty()) {
                    DropdownMenuItem(
                        text = { Text("Reactions (${message.reactions.size})") },
                        leadingIcon = {
                            Icon(imageVector = Icons.Default.EmojiEmotions, contentDescription = null, tint = SatElectricBlue)
                        },
                        onClick = {
                            showActionMenu = false
                            showReactionDetailsDialog = true
                        },
                        modifier = Modifier.testTag("view_reactions_${message.id}")
                    )
                }

                if (isOutgoing) {
                    val showReceiptRead = isGroup || readReceiptsEnabled
                    val readCount = if (showReceiptRead) message.readRecipientIds().size else 0
                    val deliveredCount = message.deliveredRecipientIds().size
                    val receiptLabel = when {
                        readCount > 0 -> "Message info • Read ($readCount)"
                        deliveredCount > 0 -> "Message info • Delivered"
                        message.status == "delivered" || (!showReceiptRead && message.status == "read") -> "Message info • Delivered"
                        showReceiptRead && message.status == "read" -> "Message info • Read"
                        else -> "Message info • Sent"
                    }
                    DropdownMenuItem(
                        text = { Text(receiptLabel) },
                        leadingIcon = {
                            Icon(
                                imageVector = if (readCount > 0 || deliveredCount > 0 || message.status != "sent") {
                                    Icons.Default.DoneAll
                                } else {
                                    Icons.Default.Done
                                },
                                contentDescription = "Message info",
                                tint = if (readCount > 0 || (showReceiptRead && message.status == "read")) SatTeal else SatSlate400
                            )
                        },
                        onClick = {
                            showActionMenu = false
                            onShowMessageInfo?.invoke()
                        },
                        modifier = Modifier.testTag("message_info_action_${message.id}")
                    )
                }

                if (!message.deleted && onPin != null) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (isPinnedMessage) stringResource(R.string.unpin_message_action)
                                else stringResource(R.string.pin_message_action)
                            )
                        },
                        leadingIcon = {
                            Icon(imageVector = Icons.Default.PushPin, contentDescription = null, tint = SatTeal)
                        },
                        onClick = {
                            showActionMenu = false
                            onPin.invoke()
                        },
                        modifier = Modifier.testTag("pin_message_action_${message.id}")
                    )
                }

                DropdownMenuItem(
                    text = { Text("Reply") },
                    leadingIcon = {
                        Icon(imageVector = Icons.AutoMirrored.Filled.Reply, contentDescription = null)
                    },
                    onClick = {
                        showActionMenu = false
                        onReply()
                    }
                )

                DropdownMenuItem(
                    text = { Text("Copy Message") },
                    leadingIcon = {
                        Icon(imageVector = Icons.Default.ContentCopy, contentDescription = null)
                    },
                    onClick = {
                        showActionMenu = false
                        onCopy()
                    }
                )

                val canTranslateMessage = !message.deleted &&
                    message.type != "poll" &&
                    message.text.isNotBlank() &&
                    onTranslate != null
                if (canTranslateMessage) {
                    val isTranslatedShowing = translationState is MessageTranslationUiState.Translated && !translationState.showOriginal
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (isTranslatedShowing) {
                                    stringResource(R.string.translate_show_original)
                                } else {
                                    stringResource(R.string.translate_message_to, preferredLanguageName)
                                }
                            )
                        },
                        leadingIcon = {
                            Icon(imageVector = Icons.Default.Translate, contentDescription = null, tint = SatElectricBlue)
                        },
                        onClick = {
                            showActionMenu = false
                            if (translationState is MessageTranslationUiState.Translated && onToggleShowOriginal != null) {
                                onToggleShowOriginal()
                            } else {
                                onTranslate.invoke()
                            }
                        },
                        modifier = Modifier.testTag("translate_message_action_${message.id}")
                    )
                }

                if (isOutgoing && message.type == "poll" && !message.pollClosed && !message.deleted && onClosePoll != null) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.poll_close_action)) },
                        leadingIcon = {
                            Icon(imageVector = Icons.Default.Lock, contentDescription = null, tint = SatElectricBlue)
                        },
                        onClick = {
                            showActionMenu = false
                            onClosePoll()
                        },
                        modifier = Modifier.testTag("close_poll_action_${message.id}")
                    )
                }

                val canEditMessage = isOutgoing &&
                    !message.deleted &&
                    message.type in listOf("text", "image", "video", "file") &&
                    message.text.isNotBlank()
                if (canEditMessage) {
                    DropdownMenuItem(
                        text = { Text("Edit Message") },
                        leadingIcon = {
                            Icon(imageVector = Icons.Default.Edit, contentDescription = null, tint = SatElectricBlue)
                        },
                        onClick = {
                            showActionMenu = false
                            onEdit()
                        },
                        modifier = Modifier.testTag("edit_message_action_${message.id}")
                    )
                }

                if (isOutgoing && !message.deleted) {
                    DropdownMenuItem(
                        text = { Text("Delete for Everyone") },
                        leadingIcon = {
                            Icon(imageVector = Icons.Default.Delete, contentDescription = null)
                        },
                        onClick = {
                            showActionMenu = false
                            onDelete()
                        }
                    )
                }

                if (!isOutgoing) {
                    DropdownMenuItem(
                        text = { Text("Report to Compliance") },
                        leadingIcon = {
                            Icon(imageVector = Icons.Default.Report, contentDescription = null)
                        },
                        onClick = {
                            showActionMenu = false
                            onReport()
                        }
                    )
                }
            }
        }
    }

    // Extended Emoji Picker Dialog
    if (showExtendedEmojiDialog) {
        Dialog(onDismissRequest = { showExtendedEmojiDialog = false }) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .padding(horizontal = 8.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "React with Emoji",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = { showExtendedEmojiDialog = false }) {
                            Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(6),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 240.dp)
                    ) {
                        items(extendedEmojis) { emoji ->
                            val isSelected = message.hasUserReacted(currentUserId, emoji)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) SatElectricBlue.copy(alpha = 0.25f)
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    )
                                    .border(
                                        width = if (isSelected) 1.5.dp else 0.dp,
                                        color = if (isSelected) SatElectricBlue else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        onReact(emoji)
                                        showExtendedEmojiDialog = false
                                    }
                                    .testTag("extended_react_$emoji")
                            ) {
                                Text(text = emoji, fontSize = 22.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    // Reaction Details Dialog
    if (showReactionDetailsDialog) {
        Dialog(onDismissRequest = { showReactionDetailsDialog = false }) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .padding(horizontal = 8.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Message Reactions (${message.reactions.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = { showReactionDetailsDialog = false }) {
                            Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                    ) {
                        items(message.reactions.toList(), key = { it.first }) { (uid, emoji) ->
                            val user = registeredUsers.firstOrNull { it.userId == uid }
                            val isSelf = uid == currentUserId
                            val userName = if (isSelf) "You"
                            else user?.displayName?.takeIf { it.isNotBlank() }
                                ?: user?.email?.substringBefore("@")
                                ?: "User_${uid.take(5)}"
                            val userHandle = if (isSelf) null
                            else user?.email?.substringBefore("@")?.takeIf { it.isNotBlank() }?.let { "@$it" }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(
                                    name = userName,
                                    avatarUrl = user?.avatarUrl,
                                    size = 38.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = userName,
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    if (userHandle != null) {
                                        Text(
                                            text = userHandle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SatTeal
                                        )
                                    }
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(text = emoji, fontSize = 16.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Format timestamp into HH:mm for message bubble display.
 */
fun formatBubbleTime(date: Date?): String {
    if (date == null) return ""
    val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
    return sdf.format(date)
}

/**
 * Format byte count into human-readable B, KB, MB, GB.
 */
fun formatBubbleFileSize(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB")
    val digitGroups = (Math.log10(bytes.toDouble()) / Math.log10(1024.0)).toInt()
    val group = digitGroups.coerceIn(0, units.size - 1)
    val value = bytes / Math.pow(1024.0, group.toDouble())
    return String.format(Locale.US, "%.1f %s", value, units[group])
}

fun buildSearchHighlightedText(
    source: String,
    query: String,
    highlightBackground: Color,
    highlightTextColor: Color
): AnnotatedString {
    val trimmedQuery = query.trim()
    if (trimmedQuery.isBlank() || source.isBlank()) {
        return AnnotatedString(source)
    }
    val lowerSource = source.lowercase(Locale.getDefault())
    val lowerQuery = trimmedQuery.lowercase(Locale.getDefault())
    return buildAnnotatedString {
        var cursor = 0
        while (cursor < source.length) {
            val matchIndex = lowerSource.indexOf(lowerQuery, startIndex = cursor)
            if (matchIndex < 0) {
                append(source.substring(cursor))
                break
            }
            if (matchIndex > cursor) {
                append(source.substring(cursor, matchIndex))
            }
            withStyle(
                SpanStyle(
                    background = highlightBackground,
                    color = highlightTextColor,
                    fontWeight = FontWeight.Bold
                )
            ) {
                append(source.substring(matchIndex, matchIndex + lowerQuery.length))
            }
            cursor = matchIndex + lowerQuery.length
        }
    }
}
