package com.example.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.R
import com.example.data.model.BlockedUser
import com.example.data.model.CallSession
import com.example.data.model.CallStatus
import com.example.data.model.Chat
import com.example.data.model.ChatRoom
import com.example.data.model.FriendRequest
import com.example.data.model.Message
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

/**
 * Play-Policy-compliant [CoroutineWorker] that checks Firestore for unread direct/group messages,
 * pending incoming friend requests, and ringing incoming calls when the app is closed, killed,
 * or after device reboot, and posts alerts to the Android Notification Center via [AppNotificationManager].
 */
class BackgroundNotificationWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val uid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
        if (uid.isNullOrBlank()) return Result.success()

        if (!NotificationSyncPrefs.isSystemNotificationsEnabled(applicationContext)) {
            return Result.success()
        }

        val notificationManager = AppNotificationManager(applicationContext)
        if (!notificationManager.hasNotificationPermission()) {
            return Result.success()
        }

        return try {
            val dbId = applicationContext.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(dbId)
            val syncResult = syncAndNotify(
                context = applicationContext,
                db = db,
                uid = uid,
                notificationManager = notificationManager
            )
            if (syncResult) Result.success() else Result.retry()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.success()
        }
    }

    internal companion object {
        private const val MAX_MESSAGE_AGE_MS = 24L * 60L * 60L * 1000L
        private const val MAX_RING_AGE_MS = 120_000L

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

            val blockedIds = fetchQuery(db.collection("users").document(uid).collection("blocked"))
                ?.toObjects(BlockedUser::class.java)
                ?.map { it.blockedUserId }
                ?.toSet()
                .orEmpty()

            val directoryUsers = fetchQuery(db.collection("users").limit(200))
                ?.toObjects(UserProfile::class.java)
                .orEmpty()
            val userMap = directoryUsers.associateBy { it.userId }

            // 1. Direct chats & Group chatRooms
            val directChats = fetchQuery(
                db.collection("chats").whereArrayContains("memberIds", uid)
            )?.toObjects(Chat::class.java).orEmpty()

            val groupRooms = fetchQuery(
                db.collection("chatRooms").whereArrayContains("memberIds", uid)
            )?.toObjects(ChatRoom::class.java).orEmpty().map { it.toChat() }

            val allChats = (directChats + groupRooms)
            val nowMs = System.currentTimeMillis()
            val wasMessagesSeeded = NotificationSyncPrefs.isMessagesSeeded(context, uid)

            val candidatePairs = mutableListOf<Pair<Chat, Message>>()
            for (chat in allChats) {
                if (chat.id.isBlank()) continue
                val collection = if (chat.type == "group" && groupRooms.any { it.id == chat.id }) {
                    "chatRooms"
                } else {
                    "chats"
                }
                // Check chats whose lastMessage wasn't from uid or any group/direct when unread
                if (chat.lastSenderId == uid) continue

                val messagesSnap = fetchQuery(
                    db.collection(collection).document(chat.id)
                        .collection("messages")
                        .orderBy("createdAt", Query.Direction.DESCENDING)
                        .limit(5)
                ) ?: continue

                val unreadLatest = messagesSnap.toObjects(Message::class.java)
                    .firstOrNull { msg ->
                        msg.id.isNotBlank() &&
                            msg.senderId != uid &&
                            !blockedIds.contains(msg.senderId) &&
                            msg.readBy[uid] != true &&
                            !msg.deleted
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
            val friendRequestsSnap = fetchQuery(
                db.collection("friendRequests").whereArrayContains("participantIds", uid)
            )
            val incomingPending = friendRequestsSnap?.toObjects(FriendRequest::class.java)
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
            val callsSnap = fetchQuery(
                db.collection("calls").whereArrayContains("participantIds", uid)
            )
            val ringingCalls = callsSnap?.toObjects(CallSession::class.java)
                .orEmpty()
                .filter { session ->
                    session.calleeId == uid &&
                        session.resolvedStatus() == CallStatus.RINGING &&
                        !blockedIds.contains(session.callerId)
                }

            for (call in ringingCalls) {
                val startedMs = call.startedAt?.toDate()?.time ?: call.createdAt?.toDate()?.time
                val isFreshCall = startedMs == null || (nowMs - startedMs) <= MAX_RING_AGE_MS
                if (isFreshCall && NotificationSyncPrefs.markCallNotifiedIfNew(context, uid, call.id)) {
                    notificationManager.showIncomingCallNotification(
                        callId = call.id,
                        callerName = call.peerName(uid),
                        isVideoCall = call.isVideoCall()
                    )
                }
            }

            return true
        }

        private suspend fun fetchQuery(query: Query): QuerySnapshot? {
            return try {
                query.get(Source.SERVER).await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                try {
                    query.get(Source.DEFAULT).await()
                } catch (e2: CancellationException) {
                    throw e2
                } catch (_: Exception) {
                    null
                }
            }
        }
    }
}
