package com.example.ui.screens.chat

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Chat
import com.example.data.model.Message
import com.example.data.model.UserProfile
import com.example.ui.components.ChatThemeBackdrop
import com.example.ui.components.MessageStatusIndicator
import com.example.ui.components.UserAvatar
import com.example.ui.theme.ResolvedChatTheme
import com.example.ui.theme.SatElectricBlue
import com.example.ui.theme.SatNavyDark
import com.example.ui.theme.SatTeal
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

internal fun formatReceiptTimestamp(
    timestamp: Timestamp?,
    nowMs: Long = System.currentTimeMillis(),
    locale: Locale = Locale.getDefault()
): String? {
    val date = timestamp?.toDate() ?: return null
    val timeFormatter = SimpleDateFormat("h:mm a", locale)
    val timeStr = timeFormatter.format(date)

    val nowCal = Calendar.getInstance().apply { timeInMillis = nowMs }
    val targetCal = Calendar.getInstance().apply { time = date }

    val sameDay = nowCal.get(Calendar.YEAR) == targetCal.get(Calendar.YEAR) &&
        nowCal.get(Calendar.DAY_OF_YEAR) == targetCal.get(Calendar.DAY_OF_YEAR)
    if (sameDay) return "Today, $timeStr"

    val yesterdayCal = Calendar.getInstance().apply {
        timeInMillis = nowMs
        add(Calendar.DAY_OF_YEAR, -1)
    }
    val isYesterday = yesterdayCal.get(Calendar.YEAR) == targetCal.get(Calendar.YEAR) &&
        yesterdayCal.get(Calendar.DAY_OF_YEAR) == targetCal.get(Calendar.DAY_OF_YEAR)
    if (isYesterday) return "Yesterday, $timeStr"

    val dateFormatter = if (nowCal.get(Calendar.YEAR) == targetCal.get(Calendar.YEAR)) {
        SimpleDateFormat("MMM d", locale)
    } else {
        SimpleDateFormat("MMM d, yyyy", locale)
    }
    return "${dateFormatter.format(date)}, $timeStr"
}

private fun formatMessageTimeOnly(timestamp: Timestamp?): String {
    val date = timestamp?.toDate() ?: Date()
    return SimpleDateFormat("h:mm a", Locale.getDefault()).format(date)
}

private fun resolveDisplayName(
    userId: String,
    chat: Chat,
    directoryUsers: List<UserProfile>
): String {
    val dir = directoryUsers.firstOrNull { it.userId == userId }
    return dir?.displayName?.takeIf { it.isNotBlank() }
        ?: chat.participantNames[userId]?.takeIf { it.isNotBlank() }
        ?: dir?.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
        ?: "Member"
}

private fun messagePreviewLabel(message: Message): String {
    if (message.deleted) return "This message was deleted"
    return when (message.type) {
        "image" -> if (message.text.isNotBlank()) "📷 ${message.text}" else "📷 Photo"
        "video" -> if (message.text.isNotBlank()) "🎬 ${message.text}" else "🎬 Video"
        "audio" -> "🎤 Voice message"
        "sticker" -> if (message.text.isNotBlank()) "🎭 ${message.text}" else "🎭 Sticker"
        "gif" -> if (message.text.isNotBlank()) "🎞️ ${message.text}" else "🎞️ GIF"
        "file" -> message.fileName?.takeIf { it.isNotBlank() }?.let { "📎 $it" } ?: "📎 Attachment"
        "poll" -> "📊 ${message.pollQuestion?.takeIf { it.isNotBlank() } ?: message.text}"
        else -> message.text
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessageInfoScreen(
    message: Message,
    chat: Chat,
    directoryUsers: List<UserProfile>,
    resolvedChatTheme: ResolvedChatTheme? = null,
    readReceiptsEnabled: Boolean = true,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val isGroup = chat.type == "group"
    val showDirectReceipts = isGroup || readReceiptsEnabled
    val readIds = remember(message) { message.readRecipientIds() }
    val deliveredOnlyIds = remember(message) { message.deliveredOnlyRecipientIds() }
    val recipientIds = remember(chat.memberIds, message.memberIds, message.senderId) {
        (chat.memberIds.ifEmpty { message.memberIds })
            .filter { it.isNotBlank() && it != message.senderId }
            .distinct()
    }
    val rawResolvedStatus = remember(message) { message.resolvedDeliveryStatus() }
    val resolvedStatus = if (!showDirectReceipts && rawResolvedStatus == "read") "delivered" else rawResolvedStatus
    val bubbleColor = resolvedChatTheme?.outgoingBubbleColor ?: MaterialTheme.colorScheme.primaryContainer
    val bubbleTextColor = resolvedChatTheme?.outgoingTextColor ?: MaterialTheme.colorScheme.onPrimaryContainer

    val readTimestampText = remember(message.readAt, message.readBy) {
        formatReceiptTimestamp(message.latestReadTimestamp())
    }
    val deliveredTimestampText = remember(message.deliveredAt, message.deliveredBy, message.readAt) {
        formatReceiptTimestamp(message.latestDeliveredTimestamp())
    }
    val sentTimestampText = remember(message.createdAt) {
        formatReceiptTimestamp(message.createdAt)
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("message_info_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                },
                title = {
                    Text(
                        text = stringResource(R.string.message_info_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = SatNavyDark.copy(alpha = 0.88f)
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
        modifier = modifier
            .fillMaxSize()
            .testTag("message_info_screen")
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
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                // Wallpapered preview header matching WhatsApp Message Info layout
                item(key = "preview_header") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SatNavyDark)
                    ) {
                        if (resolvedChatTheme != null) {
                            ChatThemeBackdrop(
                                theme = resolvedChatTheme,
                                modifier = Modifier.matchParentSize()
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                SatNavyDark,
                                                Color(0xFF0D1D35)
                                            )
                                        )
                                    )
                            )
                        }

                        // Subtle dark scrim so preview bubble always pops cleanly
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(Color.Black.copy(alpha = 0.2f))
                        )

                        Row(
                            horizontalArrangement = Arrangement.End,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 22.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(
                                    topStart = 16.dp,
                                    topEnd = 4.dp,
                                    bottomStart = 16.dp,
                                    bottomEnd = 16.dp
                                ),
                                color = bubbleColor,
                                shadowElevation = 3.dp,
                                modifier = Modifier
                                    .widthIn(max = 310.dp)
                                    .testTag("message_info_preview_bubble")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    if (!message.replyToText.isNullOrBlank()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(bottom = 6.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Color.Black.copy(alpha = 0.14f))
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .width(4.dp)
                                                    .height(44.dp)
                                                    .background(SatElectricBlue)
                                            )
                                            Column(
                                                modifier = Modifier
                                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                            ) {
                                                Text(
                                                    text = message.replyToSender?.takeIf { it.isNotBlank() } ?: "Reply",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = SatElectricBlue,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = message.replyToText,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = bubbleTextColor.copy(alpha = 0.85f),
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }

                                    Text(
                                        text = messagePreviewLabel(message),
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontStyle = if (message.deleted) FontStyle.Italic else FontStyle.Normal,
                                        color = bubbleTextColor
                                    )

                                    Spacer(modifier = Modifier.height(4.dp))

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.End,
                                        modifier = Modifier.align(Alignment.End)
                                    ) {
                                        if (message.edited && !message.deleted) {
                                            Text(
                                                text = "Edited",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontStyle = FontStyle.Italic,
                                                color = bubbleTextColor.copy(alpha = 0.65f)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                        }
                                        Text(
                                            text = formatMessageTimeOnly(message.createdAt),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = bubbleTextColor.copy(alpha = 0.72f)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        MessageStatusIndicator(
                                            status = resolvedStatus,
                                            isOutgoing = true,
                                            isRead = showDirectReceipts && readIds.isNotEmpty(),
                                            outgoingContentColor = bubbleTextColor
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "top_spacer") {
                    Spacer(modifier = Modifier.height(14.dp))
                }

                if (!isGroup) {
                    // Direct 1-on-1 Receipt Card matching screenshot
                    item(key = "direct_receipt_card") {
                        val isRead = showDirectReceipts && (readIds.isNotEmpty() || rawResolvedStatus == "read")
                        val isDelivered = rawResolvedStatus == "read" ||
                            readIds.isNotEmpty() ||
                            message.deliveredRecipientIds().isNotEmpty() ||
                            rawResolvedStatus == "delivered"

                        ReceiptCardSurface(modifier = Modifier.padding(horizontal = 16.dp)) {
                            DirectReceiptRow(
                                icon = Icons.Default.DoneAll,
                                iconTint = if (isRead) SatTeal else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                title = stringResource(R.string.message_info_read),
                                subtitle = when {
                                    !showDirectReceipts -> stringResource(R.string.read_receipts_disabled_notice)
                                    readTimestampText != null -> readTimestampText
                                    isRead -> stringResource(R.string.message_info_read)
                                    else -> stringResource(R.string.message_info_not_read_yet)
                                },
                                modifier = Modifier.testTag("message_info_read_row")
                            )

                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                            )

                            DirectReceiptRow(
                                icon = Icons.Default.DoneAll,
                                iconTint = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                                    alpha = if (isDelivered) 0.85f else 0.45f
                                ),
                                title = stringResource(R.string.message_info_delivered),
                                subtitle = when {
                                    deliveredTimestampText != null -> deliveredTimestampText
                                    isDelivered -> stringResource(R.string.message_info_delivered)
                                    else -> stringResource(R.string.message_info_not_delivered_yet)
                                },
                                modifier = Modifier.testTag("message_info_delivered_row")
                            )

                            if (sentTimestampText != null) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                )
                                DirectReceiptRow(
                                    icon = Icons.Default.Done,
                                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    title = stringResource(R.string.message_info_sent),
                                    subtitle = sentTimestampText,
                                    modifier = Modifier.testTag("message_info_sent_row")
                                )
                            }
                        }
                    }
                } else {
                    // Group / Subgroup Read section
                    item(key = "group_read_card") {
                        val remainingToRead = (recipientIds.size - readIds.size).coerceAtLeast(0)
                        ReceiptCardSurface(
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .testTag("message_info_read_section")
                        ) {
                            GroupSectionHeader(
                                icon = Icons.Default.DoneAll,
                                iconTint = SatTeal,
                                title = stringResource(R.string.message_info_read),
                                countLabel = if (recipientIds.isNotEmpty()) "${readIds.size}/${recipientIds.size}" else "${readIds.size}"
                            )
                            if (readIds.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.message_info_not_read_yet),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                                )
                            } else {
                                readIds.forEachIndexed { idx, uid ->
                                    if (idx > 0) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(start = 64.dp, end = 16.dp),
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                        )
                                    }
                                    RecipientReceiptRow(
                                        name = resolveDisplayName(uid, chat, directoryUsers),
                                        avatarUrl = directoryUsers.firstOrNull { it.userId == uid }?.avatarUrl,
                                        timestampText = formatReceiptTimestamp(message.effectiveReadTimestampFor(uid))
                                            ?: stringResource(R.string.message_info_read),
                                        testTag = "message_info_reader_$uid"
                                    )
                                }
                            }
                            if (remainingToRead > 0) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                )
                                Text(
                                    text = stringResource(R.string.message_info_remaining, remainingToRead),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }

                    item(key = "group_spacer_1") { Spacer(modifier = Modifier.height(12.dp)) }

                    // Group / Subgroup Delivered section
                    item(key = "group_delivered_card") {
                        ReceiptCardSurface(
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .testTag("message_info_delivered_section")
                        ) {
                            GroupSectionHeader(
                                icon = Icons.Default.DoneAll,
                                iconTint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                                title = stringResource(R.string.message_info_delivered),
                                countLabel = "${deliveredOnlyIds.size}"
                            )
                            if (deliveredOnlyIds.isEmpty()) {
                                val emptyText = if (readIds.isNotEmpty() && readIds.size >= recipientIds.size && recipientIds.isNotEmpty()) {
                                    "All participants have read this message"
                                } else {
                                    stringResource(R.string.message_info_not_delivered_yet)
                                }
                                Text(
                                    text = emptyText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                                )
                            } else {
                                deliveredOnlyIds.forEachIndexed { idx, uid ->
                                    if (idx > 0) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(start = 64.dp, end = 16.dp),
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                        )
                                    }
                                    RecipientReceiptRow(
                                        name = resolveDisplayName(uid, chat, directoryUsers),
                                        avatarUrl = directoryUsers.firstOrNull { it.userId == uid }?.avatarUrl,
                                        timestampText = formatReceiptTimestamp(message.effectiveDeliveredTimestampFor(uid))
                                            ?: stringResource(R.string.message_info_delivered),
                                        testTag = "message_info_delivered_$uid"
                                    )
                                }
                            }
                        }
                    }

                    if (sentTimestampText != null) {
                        item(key = "group_spacer_2") { Spacer(modifier = Modifier.height(12.dp)) }
                        item(key = "group_sent_card") {
                            ReceiptCardSurface(modifier = Modifier.padding(horizontal = 16.dp)) {
                                DirectReceiptRow(
                                    icon = Icons.Default.Done,
                                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    title = stringResource(R.string.message_info_sent),
                                    subtitle = sentTimestampText,
                                    modifier = Modifier.testTag("message_info_sent_row")
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReceiptCardSurface(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 2.dp,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            content()
        }
    }
}

@Composable
private fun DirectReceiptRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun GroupSectionHeader(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    countLabel: String
) {
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = iconTint.copy(alpha = 0.14f)
            ) {
                Text(
                    text = countLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = iconTint,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
    }
}

@Composable
private fun RecipientReceiptRow(
    name: String,
    avatarUrl: String?,
    timestampText: String,
    testTag: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag(testTag)
    ) {
        UserAvatar(
            name = name,
            avatarUrl = avatarUrl,
            size = 38.dp
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = timestampText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
