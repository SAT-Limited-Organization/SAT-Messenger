package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.Chat
import com.example.data.model.ChatRoom
import com.example.data.model.ChatSession
import com.example.data.model.Message
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class ChatRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing chats.")
    }

    private suspend fun resolveChatCollection(chatId: String): String {
        return try {
            val roomDoc = db.collection("chatRooms").document(chatId).get().await()
            if (roomDoc.exists()) "chatRooms" else "chats"
        } catch (e: Exception) {
            "chats"
        }
    }

    fun observeUserChats(userId: String): Flow<List<Chat>> {
        val chatsFlow = db.collection("chats")
            .whereArrayContains("memberIds", userId)
            .snapshots()
            .map { it.toObjects(Chat::class.java) }
            .catch { emit(emptyList()) }

        val roomsFlow = db.collection("chatRooms")
            .whereArrayContains("memberIds", userId)
            .snapshots()
            .map { it.toObjects(ChatRoom::class.java).map { room -> room.toChat() } }
            .catch { emit(emptyList()) }

        val sessionsFlow = db.collection("users").document(userId)
            .collection("chatSessions")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ChatSession::class.java)
                    .filter { it.chatId.isNotBlank() }
                    .associateBy { it.chatId }
            }
            .catch { emit(emptyMap()) }

        return combine(chatsFlow, roomsFlow, sessionsFlow) { directChats, groupRooms, sessions ->
            (directChats + groupRooms)
                .map { chat ->
                    val session = sessions[chat.id]
                    if (session != null) {
                        chat.copy(
                            isPinned = session.isPinned,
                            isMuted = session.isMuted,
                            pinnedAtMs = session.pinnedAtMs,
                            lastLocalReadAtMs = session.lastLocalReadAtMs
                        )
                    } else {
                        chat
                    }
                }
                .sortedWith(
                    compareByDescending<Chat> { it.isPinned }
                        .thenByDescending {
                            it.lastTimestamp?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: it.pinnedAtMs ?: 0L
                        }
                        .thenByDescending { it.pinnedAtMs ?: 0L }
                )
        }
    }

    fun observeUserChatRooms(userId: String): Flow<List<ChatRoom>> {
        val path = "chatRooms"
        return db.collection(path)
            .whereArrayContains("memberIds", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ChatRoom::class.java).sortedByDescending {
                    it.lastTimestamp?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L
                }
            }
            .catch { error ->
                if (error is Exception) handleFirestoreError(error, OperationType.LIST, path)
                emit(emptyList())
            }
    }

    fun observeChat(chatId: String): Flow<Chat?> {
        val chatFlow = db.collection("chats").document(chatId)
            .snapshots()
            .map { it.toObject(Chat::class.java) }
            .catch { emit(null) }

        val roomFlow = db.collection("chatRooms").document(chatId)
            .snapshots()
            .map { it.toObject(ChatRoom::class.java)?.toChat() }
            .catch { emit(null) }

        return combine(chatFlow, roomFlow) { directChat, roomChat ->
            directChat ?: roomChat
        }
    }

    suspend fun setTyping(chatId: String, isTyping: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("No current user"))
        val collection = resolveChatCollection(chatId)
        val path = "$collection/$chatId"
        return try {
            db.collection(collection).document(chatId).update(
                mapOf(
                    "isTyping.$uid" to isTyping
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            try {
                db.collection(collection).document(chatId).set(
                    mapOf("isTyping" to mapOf(uid to isTyping)),
                    com.google.firebase.firestore.SetOptions.merge()
                ).await()
                Result.success(Unit)
            } catch (mergeError: Exception) {
                handleFirestoreError(mergeError, OperationType.UPDATE, path)
                Result.failure(mergeError)
            }
        }
    }

    suspend fun getOrCreateDirectChat(
        targetUserId: String,
        targetUserName: String,
        currentUserName: String
    ): Result<String> {
        val uid = requireUserId()
        val path = "chats"
        val isSelfChat = targetUserId == uid
        return try {
            val existing = db.collection(path)
                .whereArrayContains("memberIds", uid)
                .get()
                .await()

            val found = existing.documents.firstOrNull { doc ->
                val type = doc.getString("type") ?: "direct"
                val members = (doc.get("memberIds") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
                if (type != "direct") {
                    false
                } else if (isSelfChat) {
                    members.isNotEmpty() && members.all { it == uid }
                } else {
                    members.contains(targetUserId) && members.any { it != uid }
                }
            }

            if (found != null && found.id.isNotBlank()) {
                Result.success(found.id)
            } else {
                val chatId = UUID.randomUUID().toString()
                val memberList = if (isSelfChat) listOf(uid) else listOf(uid, targetUserId)
                val participantNamesMap = if (isSelfChat) {
                    mapOf(uid to currentUserName)
                } else {
                    mapOf(uid to currentUserName, targetUserId to targetUserName)
                }
                val payload = mutableMapOf<String, Any>(
                    "id" to chatId,
                    "type" to "direct",
                    "memberIds" to memberList,
                    "adminIds" to listOf(uid),
                    "participantNames" to participantNamesMap,
                    "lastMessageText" to if (isSelfChat) "Message yourself" else "Conversation started",
                    "lastSenderId" to uid,
                    "lastSenderName" to currentUserName,
                    "isTyping" to emptyMap<String, Boolean>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                    "lastTimestamp" to FieldValue.serverTimestamp()
                )
                if (isSelfChat) {
                    payload["name"] = "$currentUserName (You)".take(100)
                }
                db.collection(path).document(chatId).set(payload).await()
                Result.success(chatId)
            }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun createGroupRoom(
        name: String,
        description: String? = null,
        selectedMemberIds: List<String>,
        currentUserName: String,
        iconUrl: String? = null
    ): Result<String> {
        val uid = requireUserId()
        val cleanName = name.trim().take(100)
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("Group name cannot be empty."))
        }
        val cleanDesc = description?.trim()?.takeIf { it.isNotBlank() }?.take(500)
        val cleanSender = currentUserName.trim()
            .ifBlank { auth.currentUser?.displayName?.takeIf { it.isNotBlank() } ?: "SAT Member" }
            .take(100)
        val cleanLastMsg = "$cleanSender created group room \"$cleanName\"".take(5000)

        val roomId = UUID.randomUUID().toString()
        val inviteCode = InviteRepository.generateInviteCode("GRP")
        val path = "chatRooms/$roomId"
        val allMembers = (selectedMemberIds.map { it.trim() }.filter { it.isNotBlank() } + uid)
            .distinct()
            .take(200)

        return try {
            val payload = mutableMapOf<String, Any>(
                "id" to roomId,
                "name" to cleanName,
                "inviteCode" to inviteCode,
                "memberIds" to allMembers,
                "adminIds" to listOf(uid),
                "createdBy" to uid,
                "lastMessageText" to cleanLastMsg,
                "lastSenderId" to uid,
                "lastSenderName" to cleanSender,
                "isTyping" to emptyMap<String, Boolean>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
                "lastTimestamp" to FieldValue.serverTimestamp()
            )
            cleanDesc?.let { payload["description"] = it }
            iconUrl?.trim()?.takeIf { it.isNotBlank() && it.length <= 500_000 }?.let {
                payload["iconUrl"] = it
            }

            db.collection("chatRooms").document(roomId).set(payload).await()
            runCatching {
                InviteRepository.createInviteDocument(
                    db = db,
                    code = inviteCode,
                    targetType = "group",
                    targetId = roomId,
                    targetName = cleanName,
                    targetDescription = cleanDesc,
                    creatorId = uid
                )
            }
            Result.success(roomId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun createGroupChat(
        name: String,
        selectedMemberIds: List<String>,
        currentUserName: String,
        iconUrl: String? = null
    ): Result<String> {
        return createGroupRoom(name, null, selectedMemberIds, currentUserName, iconUrl)
    }

    fun observeMessages(chatId: String): Flow<List<Message>> {
        val chatsMessages = db.collection("chats").document(chatId).collection("messages")
            .snapshots()
            .map { it.toObjects(Message::class.java) }
            .catch { emit(emptyList()) }

        val roomsMessages = db.collection("chatRooms").document(chatId).collection("messages")
            .snapshots()
            .map { it.toObjects(Message::class.java) }
            .catch { emit(emptyList()) }

        return combine(chatsMessages, roomsMessages) { msg1, msg2 ->
            (if (msg1.isNotEmpty()) msg1 else msg2).sortedBy {
                it.createdAt?.toDate()?.time ?: 0L
            }
        }
    }

    suspend fun sendMessage(
        chatId: String,
        senderName: String,
        text: String,
        type: String = "text",
        attachmentUrl: String? = null,
        fileName: String? = null,
        fileSize: Long? = null,
        durationSeconds: Int? = null,
        replyTo: Message? = null,
        disappearingTimerSeconds: Long = 0L
    ): Result<String> {
        val uid = requireUserId()
        val messageId = UUID.randomUUID().toString()
        val collection = resolveChatCollection(chatId)
        val path = "$collection/$chatId/messages/$messageId"

        return try {
            val chatDoc = db.collection(collection).document(chatId).get().await()
            val memberIds = (chatDoc.get("memberIds") as? List<*>)?.filterIsInstance<String>()
                ?: listOf(uid)
            val effectiveTimerSeconds = if (disappearingTimerSeconds > 0L) {
                disappearingTimerSeconds
            } else {
                chatDoc.getLong("disappearingTimerSeconds") ?: 0L
            }

            val messagePayload = mutableMapOf<String, Any>(
                "id" to messageId,
                "chatId" to chatId,
                "senderId" to uid,
                "senderName" to senderName,
                "text" to text.trim(),
                "type" to type,
                "status" to "sent",
                "readBy" to mapOf(uid to true),
                "readAt" to emptyMap<String, Any>(),
                "deliveredBy" to emptyMap<String, Boolean>(),
                "deliveredAt" to emptyMap<String, Any>(),
                "reactions" to emptyMap<String, String>(),
                "memberIds" to memberIds,
                "deleted" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (effectiveTimerSeconds > 0L) {
                messagePayload["expiresAt"] = com.google.firebase.Timestamp(
                    java.util.Date(System.currentTimeMillis() + effectiveTimerSeconds * 1000L)
                )
            }

            attachmentUrl?.let { messagePayload["attachmentUrl"] = it }
            fileName?.let { messagePayload["fileName"] = it }
            fileSize?.let { messagePayload["fileSize"] = it }
            durationSeconds?.let { messagePayload["durationSeconds"] = it }
            replyTo?.let {
                messagePayload["replyToId"] = it.id
                messagePayload["replyToText"] = if (it.deleted) "Deleted message" else it.text.take(120)
                messagePayload["replyToSender"] = it.senderName
            }

            db.collection(collection).document(chatId)
                .collection("messages").document(messageId)
                .set(messagePayload).await()

            // Update parent chat snippet
            val previewText = when (type) {
                "image" -> if (text.isNotBlank()) "📷 $text" else "📷 Photo"
                "video" -> if (text.isNotBlank()) "🎬 $text" else "🎬 Video"
                "sticker" -> if (text.isNotBlank()) "🎭 $text" else "🎭 Sticker"
                "gif" -> if (text.isNotBlank()) "🎞️ $text" else "🎞️ GIF"
                "file" -> if (!fileName.isNullOrBlank()) "📎 $fileName" else if (text.isNotBlank()) "📎 $text" else "📎 Attachment"
                "audio" -> if (durationSeconds != null && durationSeconds > 0) {
                    val mins = durationSeconds / 60
                    val secs = durationSeconds % 60
                    "🎤 Voice message ($mins:${secs.toString().padStart(2, '0')})"
                } else {
                    "🎤 Voice message"
                }
                else -> text.trim()
            }

            db.collection(collection).document(chatId).update(
                mapOf(
                    "lastMessageText" to previewText,
                    "lastSenderId" to uid,
                    "lastSenderName" to senderName,
                    "lastTimestamp" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(messageId)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markMessagesAsDelivered(chatId: String, messageIds: List<String>? = null): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("No current user"))
        val collection = resolveChatCollection(chatId)
        val path = "$collection/$chatId/messages"
        return try {
            val targetIds = messageIds?.filter { it.isNotBlank() }?.toSet()
            val snapshot = db.collection(collection).document(chatId).collection("messages")
                .whereArrayContains("memberIds", uid)
                .get().await()

            for (doc in snapshot.documents) {
                if (targetIds != null && doc.id !in targetIds) continue
                if (doc.getString("senderId") == uid) continue
                if (doc.getBoolean("deleted") == true) continue
                val deliveredByMap = (doc.get("deliveredBy") as? Map<*, *>) ?: emptyMap<Any, Any>()
                val readByMap = (doc.get("readBy") as? Map<*, *>) ?: emptyMap<Any, Any>()
                val alreadyDelivered = deliveredByMap[uid] == true || readByMap[uid] == true
                if (!alreadyDelivered) {
                    val currentStatus = doc.getString("status") ?: "sent"
                    val updates = mutableMapOf<String, Any>(
                        "deliveredBy.$uid" to true,
                        "deliveredAt.$uid" to FieldValue.serverTimestamp()
                    )
                    if (currentStatus == "sent") {
                        updates["status"] = "delivered"
                    }
                    doc.reference.update(updates).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markMessagesAsRead(chatId: String, sendReceipts: Boolean = true): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("No current user"))
        if (!sendReceipts) {
            return setLocalLastRead(chatId, System.currentTimeMillis())
        }
        val collection = resolveChatCollection(chatId)
        val path = "$collection/$chatId/messages"
        return try {
            val unreadSnapshot = db.collection(collection).document(chatId).collection("messages")
                .whereArrayContains("memberIds", uid)
                .get().await()

            for (doc in unreadSnapshot.documents) {
                if (doc.getString("senderId") == uid) continue
                val readByMap = (doc.get("readBy") as? Map<*, *>) ?: emptyMap<Any, Any>()
                val isAlreadyRead = readByMap[uid] == true
                if (!isAlreadyRead) {
                    val deliveredByMap = (doc.get("deliveredBy") as? Map<*, *>) ?: emptyMap<Any, Any>()
                    val deliveredAtMap = (doc.get("deliveredAt") as? Map<*, *>) ?: emptyMap<Any, Any>()
                    val updates = mutableMapOf<String, Any>(
                        "readBy.$uid" to true,
                        "readAt.$uid" to FieldValue.serverTimestamp(),
                        "status" to "read"
                    )
                    if (deliveredByMap[uid] != true) {
                        updates["deliveredBy.$uid"] = true
                    }
                    if (deliveredAtMap[uid] == null) {
                        updates["deliveredAt.$uid"] = FieldValue.serverTimestamp()
                    }
                    doc.reference.update(updates).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMessage(chatId: String, messageId: String): Result<Unit> {
        val uid = requireUserId()
        val collection = resolveChatCollection(chatId)
        val path = "$collection/$chatId/messages/$messageId"
        return try {
            db.collection(collection).document(chatId)
                .collection("messages").document(messageId)
                .update(
                    mapOf(
                        "deleted" to true,
                        "text" to "This message was deleted"
                    )
                ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun editMessage(chatId: String, messageId: String, newText: String): Result<Unit> {
        val uid = requireUserId()
        val cleanText = newText.trim().take(10000)
        if (cleanText.isBlank()) {
            return Result.failure(IllegalArgumentException("Edited message cannot be empty."))
        }
        val collection = resolveChatCollection(chatId)
        val path = "$collection/$chatId/messages/$messageId"
        return try {
            val messageRef = db.collection(collection).document(chatId)
                .collection("messages").document(messageId)
            val snapshot = messageRef.get().await()
            if (!snapshot.exists()) {
                return Result.failure(IllegalStateException("Message no longer exists."))
            }
            val senderId = snapshot.getString("senderId") ?: ""
            val isDeleted = snapshot.getBoolean("deleted") ?: false
            val msgType = snapshot.getString("type") ?: "text"
            val fileName = snapshot.getString("fileName")
            if (senderId != uid) {
                return Result.failure(IllegalAccessException("You can only edit your own messages."))
            }
            if (isDeleted) {
                return Result.failure(IllegalStateException("Deleted messages cannot be edited."))
            }
            if (msgType !in listOf("text", "image", "video", "file")) {
                return Result.failure(IllegalArgumentException("This message type cannot be edited."))
            }

            messageRef.update(
                mapOf(
                    "text" to cleanText,
                    "edited" to true,
                    "editedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Refresh parent chat preview if this is the latest message
            runCatching {
                val chatRef = db.collection(collection).document(chatId)
                val latestSnapshot = chatRef.collection("messages")
                    .orderBy("createdAt", com.google.firebase.firestore.Query.Direction.DESCENDING)
                    .limit(1)
                    .get()
                    .await()
                val latestId = latestSnapshot.documents.firstOrNull()?.id
                if (latestId == messageId) {
                    val previewText = when (msgType) {
                        "image" -> "📷 $cleanText"
                        "video" -> "🎬 $cleanText"
                        "file" -> if (!fileName.isNullOrBlank()) "📎 $fileName" else "📎 $cleanText"
                        else -> cleanText
                    }.take(5000)
                    chatRef.update(
                        mapOf(
                            "lastMessageText" to previewText,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleMessageReaction(chatId: String, messageId: String, emoji: String): Result<Unit> {
        val uid = requireUserId()
        val collection = resolveChatCollection(chatId)
        val path = "$collection/$chatId/messages/$messageId"
        return try {
            val docRef = db.collection(collection).document(chatId)
                .collection("messages").document(messageId)
            val snapshot = docRef.get().await()
            val reactionsMap = (snapshot.get("reactions") as? Map<*, *>) ?: emptyMap<Any, Any>()
            val existingEmoji = reactionsMap[uid] as? String

            if (existingEmoji == emoji) {
                // Tapping the same emoji removes it
                docRef.update("reactions.$uid", FieldValue.delete()).await()
            } else {
                // Setting or replacing with new emoji
                docRef.update("reactions.$uid", emoji).await()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendPollMessage(
        chatId: String,
        senderName: String,
        question: String,
        options: List<String>,
        allowMultiple: Boolean,
        replyTo: Message? = null,
        disappearingTimerSeconds: Long = 0L
    ): Result<String> {
        val uid = requireUserId()
        val cleanQuestion = question.trim().take(280)
        val cleanOptions = options.map { it.trim().take(120) }.filter { it.isNotBlank() }.take(6)
        if (cleanQuestion.isBlank()) {
            return Result.failure(IllegalArgumentException("Poll question cannot be empty."))
        }
        if (cleanOptions.size < 2) {
            return Result.failure(IllegalArgumentException("Provide at least 2 poll options."))
        }
        val messageId = UUID.randomUUID().toString()
        val collection = resolveChatCollection(chatId)
        val path = "$collection/$chatId/messages/$messageId"

        return try {
            val chatDoc = db.collection(collection).document(chatId).get().await()
            val memberIds = (chatDoc.get("memberIds") as? List<*>)?.filterIsInstance<String>()
                ?: listOf(uid)
            val effectiveTimerSeconds = if (disappearingTimerSeconds > 0L) {
                disappearingTimerSeconds
            } else {
                chatDoc.getLong("disappearingTimerSeconds") ?: 0L
            }

            val messagePayload = mutableMapOf<String, Any>(
                "id" to messageId,
                "chatId" to chatId,
                "senderId" to uid,
                "senderName" to senderName,
                "text" to cleanQuestion,
                "type" to "poll",
                "pollQuestion" to cleanQuestion,
                "pollOptions" to cleanOptions,
                "pollVotes" to emptyMap<String, List<String>>(),
                "pollAllowMultiple" to allowMultiple,
                "pollClosed" to false,
                "status" to "sent",
                "readBy" to mapOf(uid to true),
                "readAt" to emptyMap<String, Any>(),
                "deliveredBy" to emptyMap<String, Boolean>(),
                "deliveredAt" to emptyMap<String, Any>(),
                "reactions" to emptyMap<String, String>(),
                "memberIds" to memberIds,
                "deleted" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (effectiveTimerSeconds > 0L) {
                messagePayload["expiresAt"] = com.google.firebase.Timestamp(
                    java.util.Date(System.currentTimeMillis() + effectiveTimerSeconds * 1000L)
                )
            }
            replyTo?.let {
                messagePayload["replyToId"] = it.id
                messagePayload["replyToText"] = if (it.deleted) "Deleted message" else it.text.take(120)
                messagePayload["replyToSender"] = it.senderName
            }

            db.collection(collection).document(chatId)
                .collection("messages").document(messageId)
                .set(messagePayload).await()

            val previewText = "📊 Poll: $cleanQuestion".take(5000)
            db.collection(collection).document(chatId).update(
                mapOf(
                    "lastMessageText" to previewText,
                    "lastSenderId" to uid,
                    "lastSenderName" to senderName,
                    "lastTimestamp" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(messageId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun votePoll(chatId: String, messageId: String, optionIndex: Int): Result<Unit> {
        val uid = requireUserId()
        val collection = resolveChatCollection(chatId)
        val path = "$collection/$chatId/messages/$messageId"
        return try {
            val docRef = db.collection(collection).document(chatId)
                .collection("messages").document(messageId)
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                return Result.failure(IllegalStateException("Poll no longer exists."))
            }
            val type = snapshot.getString("type")
            if (type != "poll") {
                return Result.failure(IllegalArgumentException("Message is not a poll."))
            }
            if (snapshot.getBoolean("deleted") == true) {
                return Result.failure(IllegalStateException("This poll was deleted."))
            }
            if (snapshot.getBoolean("pollClosed") == true) {
                return Result.failure(IllegalStateException("This poll is closed."))
            }
            val options = (snapshot.get("pollOptions") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
            if (optionIndex !in options.indices) {
                return Result.failure(IllegalArgumentException("Invalid poll option."))
            }
            val allowMultiple = snapshot.getBoolean("pollAllowMultiple") ?: false
            val votesMap = (snapshot.get("pollVotes") as? Map<*, *>) ?: emptyMap<Any, Any>()
            val existingSelections = (votesMap[uid] as? List<*>)?.filterIsInstance<String>() ?: emptyList()
            val optionKey = optionIndex.toString()

            val updatedSelections = if (allowMultiple) {
                if (existingSelections.contains(optionKey)) {
                    existingSelections.filterNot { it == optionKey }
                } else {
                    (existingSelections + optionKey).distinct()
                }
            } else {
                if (existingSelections.contains(optionKey)) {
                    emptyList()
                } else {
                    listOf(optionKey)
                }
            }

            if (updatedSelections.isEmpty()) {
                docRef.update("pollVotes.$uid", FieldValue.delete()).await()
            } else {
                docRef.update("pollVotes.$uid", updatedSelections).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun closePoll(chatId: String, messageId: String): Result<Unit> {
        val uid = requireUserId()
        val collection = resolveChatCollection(chatId)
        val path = "$collection/$chatId/messages/$messageId"
        return try {
            val docRef = db.collection(collection).document(chatId)
                .collection("messages").document(messageId)
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                return Result.failure(IllegalStateException("Poll no longer exists."))
            }
            if (snapshot.getString("type") != "poll") {
                return Result.failure(IllegalArgumentException("Message is not a poll."))
            }
            if (snapshot.getString("senderId") != uid) {
                return Result.failure(IllegalAccessException("Only the poll creator can close this poll."))
            }
            if (snapshot.getBoolean("pollClosed") == true) {
                return Result.success(Unit)
            }
            docRef.update("pollClosed", true).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteChat(chatId: String): Result<Unit> {
        val collection = resolveChatCollection(chatId)
        val path = "$collection/$chatId"
        return try {
            val messagesSnapshot = db.collection(collection).document(chatId).collection("messages").get().await()
            for (doc in messagesSnapshot.documents) {
                try {
                    doc.reference.delete().await()
                } catch (ignored: Exception) {}
            }
            db.collection(collection).document(chatId).delete().await()
            auth.currentUser?.uid?.let { uid ->
                try {
                    db.collection("users").document(uid)
                        .collection("chatSessions").document(chatId)
                        .delete()
                        .await()
                } catch (ignored: Exception) {}
            }
            Result.success(Unit)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun setChatPinned(chatId: String, isPinned: Boolean): Result<Unit> {
        val uid = requireUserId()
        val path = "users/$uid/chatSessions/$chatId"
        return try {
            val payload = hashMapOf<String, Any?>(
                "chatId" to chatId,
                "isPinned" to isPinned,
                "pinnedAtMs" to if (isPinned) System.currentTimeMillis() else null,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid)
                .collection("chatSessions").document(chatId)
                .set(payload, com.google.firebase.firestore.SetOptions.merge())
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun setChatMuted(chatId: String, isMuted: Boolean): Result<Unit> {
        val uid = requireUserId()
        val path = "users/$uid/chatSessions/$chatId"
        return try {
            val payload = hashMapOf<String, Any>(
                "chatId" to chatId,
                "isMuted" to isMuted,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid)
                .collection("chatSessions").document(chatId)
                .set(payload, com.google.firebase.firestore.SetOptions.merge())
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun setLocalLastRead(chatId: String, readAtMs: Long): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("No current user"))
        val path = "users/$uid/chatSessions/$chatId"
        return try {
            val payload = hashMapOf<String, Any>(
                "chatId" to chatId,
                "lastLocalReadAtMs" to readAtMs,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid)
                .collection("chatSessions").document(chatId)
                .set(payload, com.google.firebase.firestore.SetOptions.merge())
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun setDisappearingTimer(chatId: String, timerSeconds: Long): Result<Unit> {
        requireUserId()
        val allowed = setOf(0L, 86400L, 604800L, 7776000L)
        if (timerSeconds !in allowed) {
            return Result.failure(IllegalArgumentException("Unsupported disappearing timer preset."))
        }
        val collection = resolveChatCollection(chatId)
        val path = "$collection/$chatId"
        return try {
            db.collection(collection).document(chatId).update(
                mapOf(
                    "disappearingTimerSeconds" to timerSeconds,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setPinnedMessage(chatId: String, message: Message?): Result<Unit> {
        requireUserId()
        val collection = resolveChatCollection(chatId)
        val path = "$collection/$chatId"
        return try {
            val updates = if (message == null) {
                mapOf<String, Any>(
                    "pinnedMessageId" to FieldValue.delete(),
                    "pinnedMessageText" to FieldValue.delete(),
                    "pinnedMessageSender" to FieldValue.delete(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            } else {
                val preview = when {
                    message.deleted -> "Deleted message"
                    message.type == "poll" -> "📊 ${message.pollQuestion?.takeIf { it.isNotBlank() } ?: message.text}"
                    message.type == "audio" -> "🎤 Voice message"
                    message.type == "image" -> if (message.text.isNotBlank()) "📷 ${message.text}" else "📷 Photo"
                    message.type == "video" -> if (message.text.isNotBlank()) "🎬 ${message.text}" else "🎬 Video"
                    message.type == "file" -> "📎 ${message.fileName ?: message.text.ifBlank { "Attachment" }}"
                    else -> message.text.ifBlank { message.type }
                }.take(300)
                mapOf<String, Any>(
                    "pinnedMessageId" to message.id.take(128),
                    "pinnedMessageText" to preview,
                    "pinnedMessageSender" to message.senderName.ifBlank { "Member" }.take(100),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            db.collection(collection).document(chatId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun clearChat(chatId: String): Result<Unit> {
        val uid = requireUserId()
        val collection = resolveChatCollection(chatId)
        val path = "$collection/$chatId"
        return try {
            val messagesSnapshot = db.collection(collection).document(chatId).collection("messages").get().await()
            for (doc in messagesSnapshot.documents) {
                try {
                    doc.reference.delete().await()
                } catch (ignored: Exception) {}
            }
            db.collection(collection).document(chatId).update(
                mapOf(
                    "lastMessageText" to "Chat cleared",
                    "lastSenderId" to uid,
                    "lastSenderName" to (auth.currentUser?.displayName ?: "User"),
                    "lastTimestamp" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setGroupAdminRole(
        chatId: String,
        targetUserId: String,
        makeAdmin: Boolean
    ): Result<Unit> {
        val uid = requireUserId()
        val collection = resolveChatCollection(chatId)
        val path = "$collection/$chatId"
        return try {
            val docRef = db.collection(collection).document(chatId)
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                return Result.failure(IllegalArgumentException("Group room not found."))
            }
            val memberIds = (snapshot.get("memberIds") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
            val adminIds = (snapshot.get("adminIds") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
            val createdBy = snapshot.getString("createdBy").orEmpty()

            val callerIsAdmin = uid == createdBy || adminIds.contains(uid)
            if (!callerIsAdmin) {
                return Result.failure(IllegalStateException("Only group admins can manage admin roles."))
            }
            if (!memberIds.contains(targetUserId)) {
                return Result.failure(IllegalArgumentException("User is not a member of this group room."))
            }
            if (!makeAdmin) {
                if (createdBy.isNotBlank() && targetUserId == createdBy) {
                    return Result.failure(IllegalStateException("Group creator cannot be removed as admin."))
                }
                if (adminIds.size <= 1 && adminIds.contains(targetUserId)) {
                    return Result.failure(IllegalStateException("Group must have at least one admin."))
                }
            }

            val updatedAdmins = if (makeAdmin) {
                (adminIds + targetUserId + createdBy).filter { it.isNotBlank() }.distinct()
            } else {
                adminIds.filterNot { it == targetUserId }
            }

            docRef.update(
                mapOf(
                    "adminIds" to updatedAdmins,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateGroupIcon(chatId: String, iconUrl: String?): Result<Unit> {
        val uid = requireUserId()
        val collection = resolveChatCollection(chatId)
        val path = "$collection/$chatId"
        return try {
            val docRef = db.collection(collection).document(chatId)
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                return Result.failure(IllegalArgumentException("Group room not found."))
            }
            if (collection == "chats" && snapshot.getString("type") != "group") {
                return Result.failure(IllegalStateException("Icons are supported for group rooms only."))
            }
            val memberIds = (snapshot.get("memberIds") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
            val adminIds = (snapshot.get("adminIds") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
            val createdBy = snapshot.getString("createdBy").orEmpty()
            val callerAllowed = if (adminIds.isNotEmpty() || createdBy.isNotBlank()) {
                uid == createdBy || adminIds.contains(uid)
            } else {
                memberIds.contains(uid)
            }
            if (!callerAllowed) {
                return Result.failure(IllegalStateException("Only group admins can update the group icon."))
            }
            val cleanIcon = iconUrl?.trim()?.takeIf { it.isNotBlank() }
            docRef.update(
                mapOf(
                    "iconUrl" to (cleanIcon ?: FieldValue.delete()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateGroupSettings(
        chatId: String,
        name: String,
        description: String?
    ): Result<Unit> {
        val uid = requireUserId()
        val cleanName = name.trim().take(100)
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("Group room name cannot be empty."))
        }
        val cleanDesc = description?.trim()?.takeIf { it.isNotBlank() }?.take(500)
        val collection = resolveChatCollection(chatId)
        val path = "$collection/$chatId"
        return try {
            val docRef = db.collection(collection).document(chatId)
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                return Result.failure(IllegalArgumentException("Group room not found."))
            }
            if (collection == "chats" && snapshot.getString("type") != "group") {
                return Result.failure(IllegalStateException("Settings can only be edited for group rooms."))
            }
            val memberIds = (snapshot.get("memberIds") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
            val adminIds = (snapshot.get("adminIds") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
            val createdBy = snapshot.getString("createdBy").orEmpty()
            val callerAllowed = if (adminIds.isNotEmpty() || createdBy.isNotBlank()) {
                uid == createdBy || adminIds.contains(uid)
            } else {
                memberIds.contains(uid)
            }
            if (!callerAllowed) {
                return Result.failure(IllegalStateException("Only group admins can update group settings."))
            }

            docRef.update(
                mapOf(
                    "name" to cleanName,
                    "description" to (cleanDesc ?: FieldValue.delete()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val inviteCode = snapshot.getString("inviteCode")
            if (!inviteCode.isNullOrBlank()) {
                runCatching {
                    val inviteUpdates = mutableMapOf<String, Any>(
                        "targetName" to cleanName.take(120)
                    )
                    if (cleanDesc != null) {
                        inviteUpdates["targetDescription"] = cleanDesc
                    } else {
                        inviteUpdates["targetDescription"] = FieldValue.delete()
                    }
                    db.collection("invites").document(inviteCode).update(inviteUpdates).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addMembersToGroup(chatId: String, newMemberIds: List<String>): Result<Unit> {
        requireUserId()
        val cleanIds = newMemberIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (cleanIds.isEmpty()) return Result.success(Unit)
        val collection = resolveChatCollection(chatId)
        val path = "$collection/$chatId"
        return try {
            db.collection(collection).document(chatId).update(
                mapOf(
                    "memberIds" to FieldValue.arrayUnion(*cleanIds.toTypedArray()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
