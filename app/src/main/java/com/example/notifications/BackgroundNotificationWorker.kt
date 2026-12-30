package com.example.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.WorkerParameters
import com.example.BuildConfig
import com.example.R
import com.example.data.model.BlockedUser
import com.example.data.model.CallSession
import com.example.data.model.CallStatus
import com.example.data.model.Chat
import com.example.data.model.ChatRoom
import com.example.data.model.FriendRequest
import com.example.data.model.Message
import com.example.data.model.UserProfile
import com.example.data.repository.UserRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

/**
 * Play-Policy-compliant [CoroutineWorker] that powers persistent background notification
 * listening when the app is closed, process-killed, or restarted:
 * - [MODE_FCM_MESSAGE]: Processes incoming [SatFirebaseMessagingService] push payloads via
 *   expedited WorkManager execution and triggers Firestore catch-up sync.
 * - [MODE_SYNC_ALL]: Queries Firestore for unread direct/group messages, pending friend requests,
 *   and incoming ringing calls, returning [Result.retry] on transient network errors.
 * - [MODE_SYNC_TOKEN]: Syncs refreshed FCM registration tokens to `users/{uid}/settings/fcm`.
 */
class BackgroundNotificationWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val mode = inputData.getString(KEY_WORK_MODE) ?: MODE_SYNC_ALL
        val authUid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()

        if (mode == MODE_SYNC_TOKEN) {
            return handleTokenSync(authUid)
        }

        if (!NotificationSyncPrefs.isSystemNotificationsEnabled(applicationContext)) {
            return Result.success()
        }

        val notificationManager = AppNotificationManager(applicationContext)
        if (!notificationManager.hasNotificationPermission()) {
            return Result.success()
        }

        val effectiveUid = authUid ?: NotificationSyncPrefs.getLastSignedInUserId(applicationContext)
        if (effectiveUid.isNullOrBlank()) {
            return Result.success()
        }

        val db = runCatching {
            val dbId = applicationContext.getString(R.string.firestore_database_id)
            FirebaseFirestore.getInstance(dbId)
        }.getOrNull()

        return try {
            when (mode) {
                MODE_FCM_MESSAGE -> {
                    val postedFromPayload = processFcmPayload(
                        context = applicationContext,
                        db = if (authUid != null) db else null,
                        uid = effectiveUid,
                        data = inputData,
                        notificationManager = notificationManager
                    )

                    if (NotificationSyncPrefs.isSystemNotificationsEnabled(applicationContext)) {
                        BackgroundNotificationScheduler.schedulePeriodicSync(applicationContext)
                    }

                    if (authUid != null && db != null) {
                        val synced = syncAndNotify(
                            context = applicationContext,
                            db = db,
                            uid = authUid,
                            notificationManager = notificationManager
                        )
                        if (!synced) {
                            if (postedFromPayload) {
                                // Payload alert was already shown; schedule a connected catch-up sync.
                                BackgroundNotificationScheduler.scheduleBackgroundFollowUp(
                                    applicationContext,
                                    delaySeconds = 10L
                                )
                                Result.success()
                            } else if (runAttemptCount < MAX_RETRY_ATTEMPTS) {
                                Result.retry()
                            } else {
                                Result.failure()
                            }
                        } else {
                            Result.success()
                        }
                    } else {
                        Result.success()
                    }
                }

                else -> {
                    if (authUid.isNullOrBlank() || db == null) {
                        return Result.success()
                    }
                    val synced = syncAndNotify(
                        context = applicationContext,
                        db = db,
                        uid = authUid,
                        notificationManager = notificationManager
                    )
                    if (synced) {
                        Result.success()
                    } else if (runAttemptCount < MAX_RETRY_ATTEMPTS) {
                        Result.retry()
                    } else {
                        Result.failure()
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            if (runAttemptCount < MAX_RETRY_ATTEMPTS) Result.retry() else Result.failure()
        }
    }

    private suspend fun handleTokenSync(authUid: String?): Result {
        if (authUid.isNullOrBlank()) {
            // Keep token persisted in NotificationSyncPrefs until user signs in.
            return Result.success()
        }
        val token = inputData.getString(KEY_FCM_TOKEN)?.takeIf { it.isNotBlank() }
            ?: NotificationSyncPrefs.getSavedFcmToken(applicationContext)
            ?: return Result.success()

        if (NotificationSyncPrefs.isFcmTokenSynced(applicationContext, authUid, token)) {
            return Result.success()
        }

        val db = runCatching {
            val dbId = applicationContext.getString(R.string.firestore_database_id)
            FirebaseFirestore.getInstance(dbId)
        }.getOrNull() ?: return if (runAttemptCount < MAX_RETRY_ATTEMPTS) Result.retry() else Result.failure()

        val result = UserRepository(db, applicationContext).saveFcmToken(
            token = token,
            appVersion = BuildConfig.VERSION_NAME
        )
        return if (result.isSuccess) {
            NotificationSyncPrefs.markFcmTokenSynced(applicationContext, authUid, token)
            Result.success()
        } else if (runAttemptCount < MAX_RETRY_ATTEMPTS) {
            Result.retry()
        } else {
            Result.failure()
        }
    }

    internal companion object {
        const val KEY_WORK_MODE = "work_mode"
        const val MODE_SYNC_ALL = "sync_all"
        const val MODE_FCM_MESSAGE = "fcm_message"
        const val MODE_SYNC_TOKEN = "sync_token"

        const val KEY_FCM_TOKEN = "fcm_token"
        const val KEY_FCM_TYPE = "fcm_type"
        const val KEY_FCM_MESSAGE_ID = "fcm_message_id"
        const val KEY_FCM_CHAT_ID = "fcm_chat_id"
        const val KEY_FCM_CHAT_TITLE = "fcm_chat_title"
        const val KEY_FCM_SENDER_ID = "fcm_sender_id"
        const val KEY_FCM_SENDER_NAME = "fcm_sender_name"
        const val KEY_FCM_MESSAGE_TEXT = "fcm_message_text"
        const val KEY_FCM_IS_GROUP = "fcm_is_group"
        const val KEY_FCM_REQUEST_ID = "fcm_request_id"
        const val KEY_FCM_FROM_USER_ID = "fcm_from_user_id"
        const val KEY_FCM_FROM_USER_NAME = "fcm_from_user_name"
        const val KEY_FCM_CALL_ID = "fcm_call_id"
        const val KEY_FCM_CALLER_NAME = "fcm_caller_name"
        const val KEY_FCM_IS_VIDEO_CALL = "fcm_is_video_call"
        const val KEY_FCM_TITLE = "fcm_title"
        const val KEY_FCM_BODY = "fcm_body"

        private const val MAX_RETRY_ATTEMPTS = 4
        private const val MAX_MESSAGE_AGE_MS = 24L * 60L * 60L * 1000L
        private const val MAX_RING_AGE_MS = CallSession.CALL_NO_RESPONSE_TIMEOUT_MS

        private data class QueryFetchResult(
            val snapshot: QuerySnapshot?,
            val serverFailed: Boolean
        )

        suspend fun processFcmPayload(
            context: Context,
            db: FirebaseFirestore?,
            uid: String,
            data: Data,
            notificationManager: AppNotificationManager = AppNotificationManager(context)
        ): Boolean {
            if (!NotificationSyncPrefs.isSystemNotificationsEnabled(context) ||
                !notificationManager.hasNotificationPermission()
            ) {
                return false
            }

            val blockedIds = if (db != null) {
                fetchQuery(db.collection("users").document(uid).collection("blocked"))
                    .snapshot
                    ?.toObjects(BlockedUser::class.java)
                    ?.map { it.blockedUserId }
                    ?.toSet()
                    .orEmpty()
            } else {
                emptySet()
            }

            val explicitType = data.getString(KEY_FCM_TYPE)?.trim()?.lowercase().orEmpty()
            val chatId = data.getString(KEY_FCM_CHAT_ID)?.trim().orEmpty()
            val requestId = data.getString(KEY_FCM_REQUEST_ID)?.trim().orEmpty()
            val callId = data.getString(KEY_FCM_CALL_ID)?.trim().orEmpty()

            val resolvedType = when {
                explicitType.isNotBlank() -> explicitType
                callId.isNotBlank() -> "call"
                requestId.isNotBlank() -> "friend_request"
                chatId.isNotBlank() -> "message"
                else -> "broadcast"
            }

            return when (resolvedType) {
                "call" -> {
                    if (callId.isBlank()) return false
                    val callerId = data.getString(KEY_FCM_SENDER_ID)
                        ?: data.getString(KEY_FCM_FROM_USER_ID)
                    if (!callerId.isNullOrBlank() && (callerId == uid || blockedIds.contains(callerId))) {
                        return false
                    }
                    if (!NotificationSyncPrefs.markCallNotifiedIfNew(context, uid, callId)) {
                        return false
                    }
                    val callerName = data.getString(KEY_FCM_CALLER_NAME)
                        ?: data.getString(KEY_FCM_SENDER_NAME)
                        ?: data.getString(KEY_FCM_TITLE)
                        ?: context.getString(R.string.call_incoming_label)
                    val isVideoCall = data.getString(KEY_FCM_IS_VIDEO_CALL)
                        ?.equals("true", ignoreCase = true) == true
                    notificationManager.showIncomingCallNotification(
                        callId = callId,
                        callerName = callerName,
                        isVideoCall = isVideoCall
                    )
                }

                "friend_request" -> {
                    val fromUserId = data.getString(KEY_FCM_FROM_USER_ID)
                        ?: data.getString(KEY_FCM_SENDER_ID)
                        ?: ""
                    if (fromUserId.isNotBlank() && (fromUserId == uid || blockedIds.contains(fromUserId))) {
                        return false
                    }
                    val resolvedReqId = requestId.ifBlank {
                        if (fromUserId.isNotBlank()) FriendRequest.pairId(fromUserId, uid) else ""
                    }
                    if (resolvedReqId.isBlank()) return false
                    val dedupId = data.getString(KEY_FCM_MESSAGE_ID)?.takeIf { it.isNotBlank() }
                        ?: resolvedReqId
                    if (!NotificationSyncPrefs.markFriendRequestNotifiedIfNew(context, uid, dedupId)) {
                        return false
                    }
                    val fromName = data.getString(KEY_FCM_FROM_USER_NAME)
                        ?: data.getString(KEY_FCM_SENDER_NAME)
                        ?: data.getString(KEY_FCM_TITLE)
                        ?: "SAT Member"
                    notificationManager.showFriendRequestNotification(
                        requestId = resolvedReqId,
                        fromUserId = fromUserId,
                        fromUserName = fromName
                    )
                }

                "message" -> {
                    if (chatId.isBlank()) return false
                    if (db != null) {
                        val isMuted = runCatching {
                            db.collection("users").document(uid)
                                .collection("chatSessions").document(chatId)
                                .get(Source.SERVER).await()
                                .getBoolean("isMuted") == true
                        }.getOrElse {
                            runCatching {
                                db.collection("users").document(uid)
                                    .collection("chatSessions").document(chatId)
                                    .get(Source.DEFAULT).await()
                                    .getBoolean("isMuted") == true
                            }.getOrDefault(false)
                        }
                        if (isMuted) return false
                    }
                    val senderId = data.getString(KEY_FCM_SENDER_ID).orEmpty()
                    if (senderId.isNotBlank() && (senderId == uid || blockedIds.contains(senderId))) {
                        return false
                    }
                    val messageId = data.getString(KEY_FCM_MESSAGE_ID)?.takeIf { it.isNotBlank() }
                    if (messageId != null &&
                        !NotificationSyncPrefs.markMessageNotifiedIfNew(context, uid, messageId)
                    ) {
                        return false
                    }
                    val senderName = data.getString(KEY_FCM_SENDER_NAME)
                        ?: data.getString(KEY_FCM_TITLE)
                        ?: "SAT Member"
                    val chatTitle = data.getString(KEY_FCM_CHAT_TITLE)
                        ?: senderName
                    val messageText = data.getString(KEY_FCM_MESSAGE_TEXT)
                        ?: data.getString(KEY_FCM_BODY)
                        ?: "New message"
                    val isGroup = data.getString(KEY_FCM_IS_GROUP)
                        ?.equals("true", ignoreCase = true) == true
                    notificationManager.showMessageNotification(
                        chatId = chatId,
                        chatTitle = chatTitle,
                        senderName = senderName,
                        messageText = messageText,
                        isGroup = isGroup
                    )
                }

                else -> {
                    val title = data.getString(KEY_FCM_TITLE)?.takeIf { it.isNotBlank() }
                        ?: context.getString(R.string.app_name)
                    val body = data.getString(KEY_FCM_BODY)
                        ?: data.getString(KEY_FCM_MESSAGE_TEXT)
                        ?: return false
                    val dedupId = data.getString(KEY_FCM_MESSAGE_ID)
                        ?: "${title.hashCode()}:${body.hashCode()}"
                    if (!NotificationSyncPrefs.markMessageNotifiedIfNew(context, uid, "push_$dedupId")) {
                        return false
                    }
                    val notifId = (dedupId.hashCode() and 0x0FFF_FFFF).coerceAtLeast(10_000)
                    notificationManager.showBroadcastNotification(
                        title = title,
                        body = body,
                        notificationId = notifId
                    )
                }
            }
        }

        suspend fun syncAndNotify(
            context: Context,
            db: FirebaseFirestore,
            uid: String,
            notificationManager: AppNotificationManager = AppNotificationManager(context)
        ): Boolean {
            if (!NotificationSyncPrefs.isSystemNotificationsEnabled(context) ||
                !notificationManager.hasNotificationPermission()
            ) {
                return true
            }

            var anyCriticalFailure = false

            val blockedIds = fetchQuery(db.collection("users").document(uid).collection("blocked"))
                .snapshot
                ?.toObjects(BlockedUser::class.java)
                ?.map { it.blockedUserId }
                ?.toSet()
                .orEmpty()

            val mutedChatIds = fetchQuery(db.collection("users").document(uid).collection("chatSessions"))
                .snapshot
                ?.documents
                ?.filter { it.getBoolean("isMuted") == true }
                ?.map { doc -> doc.getString("chatId")?.takeIf { it.isNotBlank() } ?: doc.id }
                ?.toSet()
                .orEmpty()

            val directoryUsers = fetchQuery(db.collection("users").limit(200))
                .snapshot
                ?.toObjects(UserProfile::class.java)
                .orEmpty()
            val userMap = directoryUsers.associateBy { it.userId }

            // 1. Direct chats & Group chatRooms
            val directChatsResult = fetchQuery(
                db.collection("chats").whereArrayContains("memberIds", uid)
            )
            if (directChatsResult.snapshot == null) {
                anyCriticalFailure = true
            }
            val directChats = directChatsResult.snapshot?.toObjects(Chat::class.java).orEmpty()

            val groupRoomsResult = fetchQuery(
                db.collection("chatRooms").whereArrayContains("memberIds", uid)
            )
            if (groupRoomsResult.snapshot == null) {
                anyCriticalFailure = true
            }
            val groupRooms = groupRoomsResult.snapshot?.toObjects(ChatRoom::class.java)
                .orEmpty()
                .map { it.toChat() }

            val allChats = (directChats + groupRooms)
            val nowMs = System.currentTimeMillis()
            val wasMessagesSeeded = NotificationSyncPrefs.isMessagesSeeded(context, uid)

            val candidatePairs = mutableListOf<Pair<Chat, Message>>()
            for (chat in allChats) {
                if (chat.id.isBlank()) continue
                if (chat.id in mutedChatIds) continue
                val collection = if (chat.type == "group" && groupRooms.any { it.id == chat.id }) {
                    "chatRooms"
                } else {
                    "chats"
                }

                val messagesResult = fetchQuery(
                    db.collection(collection).document(chat.id)
                        .collection("messages")
                        .orderBy("createdAt", Query.Direction.DESCENDING)
                        .limit(5)
                )
                val messagesSnap = messagesResult.snapshot
                if (messagesSnap == null) {
                    anyCriticalFailure = true
                    continue
                }

                val unreadLatest = messagesSnap.toObjects(Message::class.java)
                    .firstOrNull { msg ->
                        msg.id.isNotBlank() &&
                            msg.senderId != uid &&
                            !blockedIds.contains(msg.senderId) &&
                            msg.readBy[uid] != true &&
                            !msg.deleted &&
                            !msg.isExpired(nowMs)
                    }

                if (unreadLatest != null) {
                    candidatePairs.add(chat to unreadLatest)
                }
            }

            for ((chat, latest) in candidatePairs) {
                val msgTimeMs = latest.createdAt?.toDate()?.time
                val isRecent = msgTimeMs == null || (nowMs - msgTimeMs) <= MAX_MESSAGE_AGE_MS
                if (!wasMessagesSeeded && !isRecent) {
                    NotificationSyncPrefs.markMessagesSeeded(context, uid, listOf(latest.id))
                    continue
                }
                if (isRecent && NotificationSyncPrefs.markMessageNotifiedIfNew(context, uid, latest.id)) {
                    val preview = when (latest.type) {
                        "image" -> if (latest.text.isNotBlank()) "📷 ${latest.text}" else "📷 Photo"
                        "video" -> if (latest.text.isNotBlank()) "🎥 ${latest.text}" else "🎥 Video clip"
                        "sticker" -> if (latest.text.isNotBlank()) "🎭 ${latest.text}" else "🎭 Sticker"
                        "gif" -> if (latest.text.isNotBlank()) "🎞️ ${latest.text}" else "🎞️ GIF"
                        "file" -> "📎 ${latest.fileName ?: "Document"}"
                        "audio" -> "🎤 Voice message"
                        else -> latest.text
                    }
                    val resolvedSender = latest.senderName.takeIf { it.isNotBlank() }
                        ?: userMap[latest.senderId]?.username
                        ?: "SAT Member"
                    val chatTitle = chat.getDisplayNameOrUsername(
                        currentUserId = uid,
                        directoryUsers = directoryUsers
                    )
                    notificationManager.showMessageNotification(
                        chatId = chat.id,
                        chatTitle = chatTitle,
                        senderName = resolvedSender,
                        messageText = preview,
                        isGroup = chat.type == "group"
                    )
                }
            }
            if (!wasMessagesSeeded) {
                NotificationSyncPrefs.markMessagesSeeded(context, uid, emptyList())
            }

            // 2. Pending incoming Friend Requests
            val friendRequestsResult = fetchQuery(
                db.collection("friendRequests").whereArrayContains("participantIds", uid)
            )
            if (friendRequestsResult.snapshot == null) {
                anyCriticalFailure = true
            }
            val incomingPending = friendRequestsResult.snapshot?.toObjects(FriendRequest::class.java)
                .orEmpty()
                .filter { req ->
                    req.status == "pending" &&
                        req.toUserId == uid &&
                        !blockedIds.contains(req.fromUserId)
                }

            for (req in incomingPending) {
                val resolvedReqId = req.id.ifBlank { FriendRequest.pairId(req.fromUserId, req.toUserId) }
                val reqTs = req.updatedAt?.toDate()?.time ?: req.createdAt?.toDate()?.time ?: 0L
                val dedupKey = "$resolvedReqId:$reqTs"
                if (NotificationSyncPrefs.markFriendRequestNotifiedIfNew(context, uid, dedupKey)) {
                    val senderName = req.fromUserName.takeIf { it.isNotBlank() }
                        ?: userMap[req.fromUserId]?.username
                        ?: "SAT Member"
                    notificationManager.showFriendRequestNotification(
                        requestId = resolvedReqId,
                        fromUserId = req.fromUserId,
                        fromUserName = senderName
                    )
                }
            }

            // 3. Incoming Ringing Calls
            val callsResult = fetchQuery(
                db.collection("calls").whereArrayContains("participantIds", uid)
            )
            if (callsResult.snapshot == null) {
                anyCriticalFailure = true
            }
            val ringingCalls = callsResult.snapshot?.toObjects(CallSession::class.java)
                .orEmpty()
                .filter { session ->
                    session.shouldRingFor(uid) &&
                        !blockedIds.contains(session.callerId)
                }

            for (call in ringingCalls) {
                val startedMs = call.startedAt?.toDate()?.time ?: call.createdAt?.toDate()?.time
                val isFreshCall = startedMs == null || (nowMs - startedMs) <= MAX_RING_AGE_MS
                if (isFreshCall && NotificationSyncPrefs.markCallNotifiedIfNew(context, uid, call.id)) {
                    notificationManager.showIncomingCallNotification(
                        callId = call.id,
                        callerName = call.displayTitle(uid),
                        isVideoCall = call.isVideoCall()
                    )
                }
            }

            return !anyCriticalFailure
        }

        private suspend fun fetchQuery(query: Query): QueryFetchResult {
            return try {
                QueryFetchResult(snapshot = query.get(Source.SERVER).await(), serverFailed = false)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                try {
                    QueryFetchResult(snapshot = query.get(Source.DEFAULT).await(), serverFailed = true)
                } catch (e2: CancellationException) {
                    throw e2
                } catch (_: Exception) {
                    QueryFetchResult(snapshot = null, serverFailed = true)
                }
            }
        }
    }
}
