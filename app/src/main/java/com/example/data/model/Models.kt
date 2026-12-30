package com.example.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

enum class AvailabilityStatus(val label: String) {
    AVAILABLE("Available"),
    BUSY("Busy"),
    AWAY("Away"),
    IN_MEETING("In a Meeting"),
    DO_NOT_DISTURB("Do Not Disturb"),
    OFFLINE("Offline");

    companion object {
        fun fromLabel(raw: String?, isOnline: Boolean): AvailabilityStatus {
            if (!isOnline) return OFFLINE
            return entries.firstOrNull { it.label.equals(raw?.trim(), ignoreCase = true) } ?: AVAILABLE
        }
    }
}

@IgnoreExtraProperties
data class UserProfile(
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val primaryUsername: String = "",
    val secondaryUsername: String? = null,
    val secondaryUsernameLower: String? = null,
    val secondaryUsernameDayKey: String? = null,
    val secondaryUsernameChangesInDay: Int = 0,
    val secondaryUsernameLastChangedAtMs: Long? = null,
    val phoneNumber: String? = null,
    val avatarUrl: String? = null,
    val statusMessage: String? = "Available",
    val availabilityStatus: String = AvailabilityStatus.AVAILABLE.label,
    @get:PropertyName("isOnline")
    @field:PropertyName("isOnline")
    val isOnline: Boolean = false,
    @ServerTimestamp val lastSeen: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val resolvedPrimaryUsername: String
        get() = primaryUsername.trim().takeIf { it.isNotBlank() }
            ?: email.substringBefore("@").trim()

    val primaryUsernameHandle: String
        get() = when {
            resolvedPrimaryUsername.isNotBlank() -> "@$resolvedPrimaryUsername"
            userId.isNotBlank() -> "@user_${userId.take(6)}"
            else -> "@user"
        }

    val secondaryUsernameHandle: String?
        get() = secondaryUsername?.trim()?.takeIf { it.isNotBlank() }?.let { "@$it" }

    val username: String
        get() = when {
            displayName.isNotBlank() -> displayName
            resolvedPrimaryUsername.isNotBlank() -> resolvedPrimaryUsername
            userId.isNotBlank() -> "user_${userId.take(6)}"
            else -> "User"
        }

    val usernameHandle: String
        get() = primaryUsernameHandle

    fun resolvedAvailability(): AvailabilityStatus {
        return AvailabilityStatus.fromLabel(availabilityStatus, isOnline)
    }
}

@IgnoreExtraProperties
data class ContactEntry(
    val contactUserId: String = "",
    val relationship: String = "friend", // "friend" or "colleague"
    val nickname: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class FriendRequest(
    val id: String = "",
    val fromUserId: String = "",
    val fromUserName: String = "",
    val fromUserAvatarUrl: String? = null,
    val toUserId: String = "",
    val toUserName: String = "",
    val toUserAvatarUrl: String? = null,
    val participantIds: List<String> = emptyList(),
    val status: String = "pending", // "pending", "accepted", "declined"
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    companion object {
        fun pairId(userA: String, userB: String): String {
            return listOf(userA, userB).sorted().joinToString("_")
        }
    }
}

@IgnoreExtraProperties
data class PrivacySettings(
    val userId: String = "",
    val readReceipts: Boolean = true,
    val lastSeenVisible: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class BlockedUser(
    val blockedUserId: String = "",
    val blockedUserName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@IgnoreExtraProperties
data class ChatSession(
    val chatId: String = "",
    @get:PropertyName("isPinned")
    @field:PropertyName("isPinned")
    val isPinned: Boolean = false,
    @get:PropertyName("isMuted")
    @field:PropertyName("isMuted")
    val isMuted: Boolean = false,
    val pinnedAtMs: Long? = null,
    val lastLocalReadAtMs: Long? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class Chat(
    val id: String = "",
    val type: String = "direct", // "direct" or "group"
    val name: String? = null,
    val description: String? = null,
    val iconUrl: String? = null,
    val inviteCode: String? = null,
    val memberIds: List<String> = emptyList(),
    val adminIds: List<String> = emptyList(),
    val createdBy: String = "",
    val lastMessageText: String? = null,
    val lastSenderId: String? = null,
    val lastSenderName: String? = null,
    val isTyping: Map<String, Boolean> = emptyMap(),
    val participantNames: Map<String, String> = emptyMap(),
    @get:PropertyName("isPinned")
    @field:PropertyName("isPinned")
    val isPinned: Boolean = false,
    @get:PropertyName("isMuted")
    @field:PropertyName("isMuted")
    val isMuted: Boolean = false,
    val pinnedAtMs: Long? = null,
    val lastLocalReadAtMs: Long? = null,
    val disappearingTimerSeconds: Long = 0L,
    val pinnedMessageId: String? = null,
    val pinnedMessageText: String? = null,
    val pinnedMessageSender: String? = null,
    @ServerTimestamp val lastTimestamp: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun getDisplayNameOrUsername(
        currentUserId: String,
        directoryUsers: List<UserProfile>
    ): String {
        if (type == "group") {
            return name?.takeIf { it.isNotBlank() } ?: "Group Room"
        }
        val otherMemberId = memberIds.firstOrNull { it != currentUserId }
        val otherUser = directoryUsers.firstOrNull { it.userId == otherMemberId }
        return when {
            otherUser != null && otherUser.displayName.isNotBlank() -> otherUser.displayName
            otherUser != null && otherUser.email.isNotBlank() -> otherUser.email.substringBefore("@")
            !otherMemberId.isNullOrBlank() && !participantNames[otherMemberId].isNullOrBlank() -> participantNames[otherMemberId]!!
            lastSenderId == otherMemberId && !lastSenderName.isNullOrBlank() -> lastSenderName
            !otherMemberId.isNullOrBlank() -> "User_${otherMemberId.take(6)}"
            else -> "User"
        }
    }

    fun getUsernameHandle(
        currentUserId: String,
        directoryUsers: List<UserProfile>
    ): String? {
        if (type == "group") return null
        val otherMemberId = memberIds.firstOrNull { it != currentUserId }
        val otherUser = directoryUsers.firstOrNull { it.userId == otherMemberId }
        return when {
            otherUser != null && otherUser.email.isNotBlank() -> "@${otherUser.email.substringBefore("@")}"
            !otherMemberId.isNullOrBlank() -> "@user_${otherMemberId.take(6)}"
            else -> null
        }
    }
}

@IgnoreExtraProperties
data class ChatRoom(
    val id: String = "",
    val name: String = "",
    val description: String? = null,
    val iconUrl: String? = null,
    val inviteCode: String? = null,
    val memberIds: List<String> = emptyList(),
    val adminIds: List<String> = emptyList(),
    val createdBy: String = "",
    val lastMessageText: String? = null,
    val lastSenderId: String? = null,
    val lastSenderName: String? = null,
    val isTyping: Map<String, Boolean> = emptyMap(),
    val disappearingTimerSeconds: Long = 0L,
    val pinnedMessageId: String? = null,
    val pinnedMessageText: String? = null,
    val pinnedMessageSender: String? = null,
    @ServerTimestamp val lastTimestamp: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toChat(): Chat = Chat(
        id = id,
        type = "group",
        name = name,
        description = description,
        iconUrl = iconUrl,
        inviteCode = inviteCode,
        memberIds = memberIds,
        adminIds = adminIds,
        createdBy = createdBy,
        lastMessageText = lastMessageText,
        lastSenderId = lastSenderId,
        lastSenderName = lastSenderName,
        isTyping = isTyping,
        participantNames = emptyMap(),
        disappearingTimerSeconds = disappearingTimerSeconds,
        pinnedMessageId = pinnedMessageId,
        pinnedMessageText = pinnedMessageText,
        pinnedMessageSender = pinnedMessageSender,
        lastTimestamp = lastTimestamp,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}

@IgnoreExtraProperties
data class Message(
    val id: String = "",
    val chatId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val text: String = "",
    val type: String = "text", // "text", "image", "file", "audio", "video", "sticker", "gif", "poll"
    val attachmentUrl: String? = null,
    val fileName: String? = null,
    val fileSize: Long? = null,
    val durationSeconds: Int? = null,
    val pollQuestion: String? = null,
    val pollOptions: List<String> = emptyList(),
    val pollVotes: Map<String, List<String>> = emptyMap(), // userId -> list of option index strings
    val pollAllowMultiple: Boolean = false,
    val pollClosed: Boolean = false,
    val replyToId: String? = null,
    val replyToText: String? = null,
    val replyToSender: String? = null,
    val status: String = "sent", // "sent", "delivered", "read"
    val readBy: Map<String, Boolean> = emptyMap(),
    val readAt: Map<String, Timestamp> = emptyMap(),
    val deliveredBy: Map<String, Boolean> = emptyMap(),
    val deliveredAt: Map<String, Timestamp> = emptyMap(),
    val reactions: Map<String, String> = emptyMap(), // userId -> emoji
    val memberIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    val deleted: Boolean = false,
    val edited: Boolean = false,
    val editedAt: Timestamp? = null,
    val expiresAt: Timestamp? = null
) {
    fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean {
        val expiry = expiresAt?.toDate()?.time ?: return false
        return nowMs >= expiry
    }
    fun getReactionsGrouped(): Map<String, List<String>> {
        if (reactions.isEmpty()) return emptyMap()
        val grouped = mutableMapOf<String, MutableList<String>>()
        reactions.forEach { (uid, emoji) ->
            if (emoji.isNotBlank()) {
                grouped.getOrPut(emoji) { mutableListOf() }.add(uid)
            }
        }
        return grouped
    }

    fun hasUserReacted(userId: String, emoji: String): Boolean {
        return reactions[userId] == emoji
    }

    fun getUserReaction(userId: String): String? {
        return reactions[userId]
    }

    fun getPollVoterIdsForOption(optionIndex: Int): List<String> {
        val key = optionIndex.toString()
        return pollVotes.entries
            .filter { (_, selections) -> selections.contains(key) }
            .map { it.key }
    }

    fun getPollOptionVoteCount(optionIndex: Int): Int {
        return getPollVoterIdsForOption(optionIndex).size
    }

    fun hasUserVotedOption(userId: String, optionIndex: Int): Boolean {
        return pollVotes[userId]?.contains(optionIndex.toString()) == true
    }

    fun totalPollVotes(): Int {
        return pollVotes.values.sumOf { selections ->
            selections.distinct().count { idx ->
                idx.toIntOrNull()?.let { it in pollOptions.indices } == true
            }
        }
    }

    fun uniquePollVoterCount(): Int {
        return pollVotes.entries.count { (_, selections) ->
            selections.any { idx ->
                idx.toIntOrNull()?.let { it in pollOptions.indices } == true
            }
        }
    }

    fun readRecipientIds(): List<String> {
        val ids = linkedSetOf<String>()
        readBy.forEach { (uid, read) ->
            if (read && uid.isNotBlank() && uid != senderId) ids.add(uid)
        }
        readAt.keys.forEach { uid ->
            if (uid.isNotBlank() && uid != senderId) ids.add(uid)
        }
        return ids.toList()
    }

    fun deliveredRecipientIds(): List<String> {
        val ids = linkedSetOf<String>()
        deliveredBy.forEach { (uid, delivered) ->
            if (delivered && uid.isNotBlank() && uid != senderId) ids.add(uid)
        }
        deliveredAt.keys.forEach { uid ->
            if (uid.isNotBlank() && uid != senderId) ids.add(uid)
        }
        ids.addAll(readRecipientIds())
        return ids.toList()
    }

    fun deliveredOnlyRecipientIds(): List<String> {
        val readers = readRecipientIds().toSet()
        return deliveredRecipientIds().filterNot { it in readers }
    }

    fun effectiveReadTimestampFor(userId: String): Timestamp? = readAt[userId]

    fun effectiveDeliveredTimestampFor(userId: String): Timestamp? =
        deliveredAt[userId] ?: readAt[userId]

    fun latestReadTimestamp(): Timestamp? =
        readRecipientIds()
            .mapNotNull { effectiveReadTimestampFor(it) }
            .maxByOrNull { it.toDate().time }

    fun latestDeliveredTimestamp(): Timestamp? =
        deliveredRecipientIds()
            .mapNotNull { effectiveDeliveredTimestampFor(it) }
            .maxByOrNull { it.toDate().time }

    fun resolvedDeliveryStatus(): String = when {
        readRecipientIds().isNotEmpty() || status == "read" -> "read"
        deliveredRecipientIds().isNotEmpty() || status == "delivered" -> "delivered"
        else -> "sent"
    }
}

@IgnoreExtraProperties
data class StatusItem(
    val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val userAvatarUrl: String? = null,
    val scopeType: String = STATUS_SCOPE_PERSONAL, // "personal", "group", "community", "channel"
    val targetId: String? = null,
    val targetName: String? = null,
    val text: String? = null,
    val mediaUrl: String? = null,
    val backgroundColor: String? = "#0A2540",
    val viewerIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val expiresAt: Timestamp? = null
) {
    fun resolvedScopeType(): String {
        return when (scopeType.trim().lowercase()) {
            "group", "subgroup" -> STATUS_SCOPE_GROUP
            "community" -> STATUS_SCOPE_COMMUNITY
            "channel" -> STATUS_SCOPE_CHANNEL
            else -> STATUS_SCOPE_PERSONAL
        }
    }

    fun isScopedStatus(): Boolean = resolvedScopeType() != STATUS_SCOPE_PERSONAL

    fun canDelete(currentUserId: String, isTargetAdmin: Boolean = false): Boolean {
        return currentUserId.isNotBlank() && (userId == currentUserId || isTargetAdmin)
    }

    companion object {
        const val STATUS_SCOPE_PERSONAL = "personal"
        const val STATUS_SCOPE_GROUP = "group"
        const val STATUS_SCOPE_COMMUNITY = "community"
        const val STATUS_SCOPE_CHANNEL = "channel"
    }
}

@IgnoreExtraProperties
data class Channel(
    val id: String = "",
    val name: String = "",
    val description: String? = null,
    val iconUrl: String? = null,
    val category: String = "General",
    @get:PropertyName("isPublic")
    @field:PropertyName("isPublic")
    val isPublic: Boolean = true,
    val allowFollowerPosts: Boolean = false,
    val allowReactions: Boolean = true,
    val inviteCode: String? = null,
    val creatorId: String = "",
    val adminIds: List<String> = emptyList(),
    val subscriberIds: List<String> = emptyList(),
    val followerCount: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class ChannelPost(
    val id: String = "",
    val channelId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val text: String = "",
    val mediaUrl: String? = null,
    val reactions: Map<String, Int> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@IgnoreExtraProperties
data class Community(
    val id: String = "",
    val name: String = "",
    val description: String? = null,
    val iconUrl: String? = null,
    val inviteCode: String? = null,
    val creatorId: String = "",
    val adminIds: List<String> = emptyList(),
    val memberIds: List<String> = emptyList(),
    val subgroupChatIds: List<String> = emptyList(),
    val announcementsChatId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class InviteLink(
    val code: String = "",
    val targetType: String = "", // "channel", "group", "community"
    val targetId: String = "",
    val targetName: String = "",
    val targetDescription: String? = null,
    val creatorId: String = "",
    val active: Boolean = true,
    val usesCount: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val shareUrl: String
        get() = "https://satmessenger.app/invite/$code"
}

@IgnoreExtraProperties
data class Report(
    val id: String = "",
    val reporterId: String = "",
    val reportedUserId: String = "",
    val reason: String = "",
    val details: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

enum class CallType(val raw: String, val label: String) {
    AUDIO("audio", "Voice Call"),
    VIDEO("video", "Video Call");

    companion object {
        fun fromRaw(raw: String?): CallType {
            return entries.firstOrNull { it.raw.equals(raw?.trim(), ignoreCase = true) } ?: AUDIO
        }
    }
}

enum class CallStatus(val raw: String, val isTerminal: Boolean) {
    RINGING("ringing", false),
    ACTIVE("active", false),
    ENDED("ended", true),
    DECLINED("declined", true),
    MISSED("missed", true);

    companion object {
        fun fromRaw(raw: String?): CallStatus {
            return entries.firstOrNull { it.raw.equals(raw?.trim(), ignoreCase = true) } ?: RINGING
        }
    }
}

@IgnoreExtraProperties
data class CallSession(
    val id: String = "",
    val chatId: String? = null,
    val callScope: String = "direct", // "direct", "group", "community"
    val groupTitle: String? = null,
    val communityId: String? = null,
    val callerId: String = "",
    val callerName: String = "",
    val callerAvatarUrl: String? = null,
    val calleeId: String = "",
    val calleeName: String = "",
    val calleeAvatarUrl: String? = null,
    val participantIds: List<String> = emptyList(),
    val activeParticipantIds: List<String> = emptyList(),
    val declinedParticipantIds: List<String> = emptyList(),
    val callType: String = CallType.AUDIO.raw,
    val status: String = CallStatus.RINGING.raw,
    val offerSdp: String? = null,
    val offerType: String? = null,
    val answerSdp: String? = null,
    val answerType: String? = null,
    val mutedParticipantIds: List<String> = emptyList(),
    val videoDisabledParticipantIds: List<String> = emptyList(),
    val durationSeconds: Int = 0,
    val endedBy: String? = null,
    @ServerTimestamp val startedAt: Timestamp? = null,
    @ServerTimestamp val answeredAt: Timestamp? = null,
    @ServerTimestamp val endedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedCallType(): CallType = CallType.fromRaw(callType)

    fun resolvedStatus(): CallStatus = CallStatus.fromRaw(status)

    fun isTerminal(): Boolean = resolvedStatus().isTerminal

    fun isVideoCall(): Boolean = resolvedCallType() == CallType.VIDEO

    fun isGroupOrCommunityCall(): Boolean =
        callScope.equals("group", ignoreCase = true) ||
            callScope.equals("community", ignoreCase = true)

    fun isCommunityCall(): Boolean = callScope.equals("community", ignoreCase = true)

    fun isParticipantMuted(userId: String): Boolean = mutedParticipantIds.contains(userId)

    fun isParticipantVideoDisabled(userId: String): Boolean = videoDisabledParticipantIds.contains(userId)

    fun shouldRingFor(userId: String): Boolean {
        if (userId.isBlank() || callerId == userId) return false
        if (resolvedStatus() != CallStatus.RINGING) return false
        return if (isGroupOrCommunityCall()) {
            participantIds.contains(userId) &&
                !declinedParticipantIds.contains(userId) &&
                !activeParticipantIds.contains(userId)
        } else {
            calleeId == userId
        }
    }

    fun displayTitle(currentUserId: String): String {
        if (isGroupOrCommunityCall()) {
            return groupTitle?.takeIf { it.isNotBlank() }
                ?: calleeName.takeIf { it.isNotBlank() }
                ?: if (isCommunityCall()) "Community Call" else "Group Call"
        }
        return peerName(currentUserId)
    }

    fun peerId(currentUserId: String): String =
        if (callerId == currentUserId) calleeId else callerId

    fun peerName(currentUserId: String): String {
        val raw = if (callerId == currentUserId) calleeName else callerName
        return raw.takeIf { it.isNotBlank() } ?: "Colleague"
    }

    fun peerAvatarUrl(currentUserId: String): String? =
        if (callerId == currentUserId) calleeAvatarUrl else callerAvatarUrl

    fun ringStartTimeMs(): Long? =
        startedAt?.toDate()?.time ?: createdAt?.toDate()?.time

    fun hasExceededNoResponseTimeout(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (resolvedStatus() != CallStatus.RINGING) return false
        val startMs = ringStartTimeMs() ?: return false
        return (nowMs - startMs) >= CALL_NO_RESPONSE_TIMEOUT_MS
    }

    fun remainingNoResponseTimeoutMs(nowMs: Long = System.currentTimeMillis()): Long {
        if (resolvedStatus() != CallStatus.RINGING) return 0L
        val startMs = ringStartTimeMs() ?: return CALL_NO_RESPONSE_TIMEOUT_MS
        return (CALL_NO_RESPONSE_TIMEOUT_MS - (nowMs - startMs)).coerceAtLeast(0L)
    }

    companion object {
        const val CALL_NO_RESPONSE_TIMEOUT_MS = 5 * 60 * 1000L // 5 minutes
    }
}

@IgnoreExtraProperties
data class CallCandidate(
    val id: String = "",
    val callId: String = "",
    val senderId: String = "",
    val role: String = "caller", // "caller" or "callee"
    val sdpMid: String = "0",
    val sdpMLineIndex: Int = 0,
    val candidate: String = "",
    val participantIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@IgnoreExtraProperties
data class CustomSticker(
    val id: String = "",
    val userId: String = "",
    val label: String = "",
    val imageUrl: String = "",
    val sourceType: String = "whatsapp", // "whatsapp", "device", "share"
    val linkedPhoneNumber: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)
