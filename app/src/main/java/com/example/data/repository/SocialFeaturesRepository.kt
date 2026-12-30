package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.Channel
import com.example.data.model.ChannelPost
import com.example.data.model.Community
import com.example.data.model.StatusItem
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date
import java.util.UUID

class SocialFeaturesRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be authenticated to perform this operation.")
    }

    // ==========================================
    // 1. Statuses (WhatsApp 24-hr disappearing updates)
    // ==========================================

    fun observeStatuses(): Flow<List<StatusItem>> {
        val path = "statuses"
        return db.collection("statuses")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                val nowSeconds = Timestamp.now().seconds
                snapshot.toObjects(StatusItem::class.java).filter { status ->
                    // Exclude statuses that expired (24 hours)
                    status.expiresAt == null || status.expiresAt.seconds > nowSeconds
                }
            }
            .catch { error ->
                if (error is Exception) handleFirestoreError(error, OperationType.LIST, path)
                emit(emptyList())
            }
    }

    suspend fun postStatus(
        userName: String,
        userAvatarUrl: String?,
        text: String?,
        mediaUrl: String?,
        backgroundColor: String? = "#0A2540",
        scopeType: String = StatusItem.STATUS_SCOPE_PERSONAL,
        targetId: String? = null,
        targetName: String? = null
    ): Result<String> {
        val uid = requireUserId()
        val statusId = UUID.randomUUID().toString()
        val path = "statuses/$statusId"
        return try {
            val cleanText = text?.trim()?.takeIf { it.isNotBlank() }
            val cleanMedia = mediaUrl?.trim()?.takeIf { it.isNotBlank() }
            if (cleanText == null && cleanMedia == null) {
                return Result.failure(IllegalArgumentException("Enter status text or attach media before sharing."))
            }
            val normalizedScope = when (scopeType.trim().lowercase()) {
                "group", "subgroup" -> StatusItem.STATUS_SCOPE_GROUP
                "community" -> StatusItem.STATUS_SCOPE_COMMUNITY
                "channel" -> StatusItem.STATUS_SCOPE_CHANNEL
                else -> StatusItem.STATUS_SCOPE_PERSONAL
            }
            val cleanTargetId = targetId?.trim()?.takeIf { it.isNotBlank() }?.take(128)
            val cleanTargetName = targetName?.trim()?.takeIf { it.isNotBlank() }?.take(120)
            if (normalizedScope != StatusItem.STATUS_SCOPE_PERSONAL && cleanTargetId == null) {
                return Result.failure(IllegalArgumentException("Select a target $normalizedScope before sharing status."))
            }
            val safeUserName = userName.trim().ifBlank { "SAT Member" }.take(100)
            val nowMs = System.currentTimeMillis()
            val expiresAtDate = Date(nowMs + 24 * 60 * 60 * 1000L) // 24 hours later
            val payload = mutableMapOf<String, Any>(
                "id" to statusId,
                "userId" to uid,
                "userName" to safeUserName,
                "scopeType" to normalizedScope,
                "viewerIds" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "expiresAt" to Timestamp(expiresAtDate)
            )
            if (normalizedScope != StatusItem.STATUS_SCOPE_PERSONAL && cleanTargetId != null) {
                payload["targetId"] = cleanTargetId
                cleanTargetName?.let { payload["targetName"] = it }
            }
            userAvatarUrl?.takeIf { it.isNotBlank() }?.let { payload["userAvatarUrl"] = it }
            cleanText?.let { payload["text"] = it.take(1000) }
            cleanMedia?.let { payload["mediaUrl"] = it }
            backgroundColor?.takeIf { it.isNotBlank() }?.let { payload["backgroundColor"] = it.take(20) }

            db.collection("statuses").document(statusId).set(payload).await()
            Result.success(statusId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun markStatusViewed(statusId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val path = "statuses/$statusId"
        return try {
            db.collection("statuses").document(statusId)
                .update("viewerIds", FieldValue.arrayUnion(uid))
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStatus(statusId: String): Result<Unit> {
        val path = "statuses/$statusId"
        return try {
            db.collection("statuses").document(statusId).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ==========================================
    // 2. Channels (WhatsApp-style Broadcast Channels)
    // ==========================================

    fun observeChannels(): Flow<List<Channel>> {
        val path = "channels"
        return db.collection("channels")
            .orderBy("followerCount", Query.Direction.DESCENDING)
            .snapshots()
            .map { it.toObjects(Channel::class.java) }
            .catch { error ->
                if (error is Exception) handleFirestoreError(error, OperationType.LIST, path)
                emit(emptyList())
            }
    }

    suspend fun createChannel(
        name: String,
        description: String?,
        iconUrl: String?,
        category: String = "General",
        isPublic: Boolean = true,
        allowFollowerPosts: Boolean = false,
        allowReactions: Boolean = true
    ): Result<String> {
        val uid = requireUserId()
        val channelId = UUID.randomUUID().toString()
        val inviteCode = InviteRepository.generateInviteCode("CHN")
        val path = "channels/$channelId"
        return try {
            val payload = mutableMapOf<String, Any>(
                "id" to channelId,
                "name" to name.trim(),
                "category" to category.trim().ifBlank { "General" },
                "isPublic" to isPublic,
                "allowFollowerPosts" to allowFollowerPosts,
                "allowReactions" to allowReactions,
                "inviteCode" to inviteCode,
                "creatorId" to uid,
                "adminIds" to listOf(uid),
                "subscriberIds" to listOf(uid),
                "followerCount" to 1,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            description?.takeIf { it.isNotBlank() }?.let { payload["description"] = it.trim() }
            iconUrl?.takeIf { it.isNotBlank() }?.let { payload["iconUrl"] = it }

            db.collection("channels").document(channelId).set(payload).await()
            InviteRepository.createInviteDocument(
                db = db,
                code = inviteCode,
                targetType = "channel",
                targetId = channelId,
                targetName = name.trim(),
                targetDescription = description?.trim(),
                creatorId = uid
            )
            Result.success(channelId)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateChannelSettings(
        channelId: String,
        name: String,
        description: String?,
        category: String,
        isPublic: Boolean,
        allowFollowerPosts: Boolean,
        allowReactions: Boolean,
        inviteCode: String? = null
    ): Result<Unit> {
        val path = "channels/$channelId"
        return try {
            val updates = mutableMapOf<String, Any>(
                "name" to name.trim(),
                "category" to category.trim().ifBlank { "General" },
                "isPublic" to isPublic,
                "allowFollowerPosts" to allowFollowerPosts,
                "allowReactions" to allowReactions,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val cleanDesc = description?.trim()
            if (!cleanDesc.isNullOrBlank()) {
                updates["description"] = cleanDesc
            } else {
                updates["description"] = FieldValue.delete()
            }

            db.collection("channels").document(channelId).update(updates).await()

            if (!inviteCode.isNullOrBlank()) {
                try {
                    val inviteUpdates = mutableMapOf<String, Any>(
                        "targetName" to name.trim().take(120)
                    )
                    if (!cleanDesc.isNullOrBlank()) {
                        inviteUpdates["targetDescription"] = cleanDesc.take(500)
                    }
                    db.collection("invites").document(inviteCode).update(inviteUpdates).await()
                } catch (_: Exception) {
                    // Best-effort sync of invite metadata
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateChannelIcon(channelId: String, iconUrl: String?): Result<Unit> {
        val uid = requireUserId()
        val path = "channels/$channelId"
        return try {
            val docRef = db.collection("channels").document(channelId)
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                return Result.failure(IllegalArgumentException("Channel not found."))
            }
            val creatorId = snapshot.getString("creatorId").orEmpty()
            val adminIds = (snapshot.get("adminIds") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
            if (uid != creatorId && !adminIds.contains(uid)) {
                return Result.failure(IllegalStateException("Only channel admins can update the channel icon."))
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

    suspend fun deleteChannel(channelId: String, inviteCode: String? = null): Result<Unit> {
        val path = "channels/$channelId"
        return try {
            val postsSnapshot = db.collection("channels").document(channelId)
                .collection("posts").get().await()
            for (doc in postsSnapshot.documents) {
                try {
                    doc.reference.delete().await()
                } catch (_: Exception) {
                }
            }
            db.collection("channels").document(channelId).delete().await()
            if (!inviteCode.isNullOrBlank()) {
                try {
                    db.collection("invites").document(inviteCode).delete().await()
                } catch (_: Exception) {
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleFollowChannel(channel: Channel): Result<Boolean> {
        val uid = requireUserId()
        val path = "channels/${channel.id}"
        val isFollowing = channel.subscriberIds.contains(uid)
        return try {
            if (isFollowing) {
                val updatedCount = (channel.subscriberIds.size - 1).coerceAtLeast(0)
                db.collection("channels").document(channel.id).update(
                    mapOf(
                        "subscriberIds" to FieldValue.arrayRemove(uid),
                        "followerCount" to updatedCount
                    )
                ).await()
                Result.success(false)
            } else {
                val updatedCount = channel.subscriberIds.size + 1
                db.collection("channels").document(channel.id).update(
                    mapOf(
                        "subscriberIds" to FieldValue.arrayUnion(uid),
                        "followerCount" to updatedCount
                    )
                ).await()
                Result.success(true)
            }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeChannelPosts(channelId: String): Flow<List<ChannelPost>> {
        val path = "channels/$channelId/posts"
        return db.collection("channels").document(channelId)
            .collection("posts")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { it.toObjects(ChannelPost::class.java) }
            .catch { error ->
                if (error is Exception) handleFirestoreError(error, OperationType.LIST, path)
                emit(emptyList())
            }
    }

    suspend fun postToChannel(
        channelId: String,
        authorName: String,
        text: String,
        mediaUrl: String? = null
    ): Result<String> {
        val uid = requireUserId()
        val postId = UUID.randomUUID().toString()
        val path = "channels/$channelId/posts/$postId"
        return try {
            val payload = mutableMapOf<String, Any>(
                "id" to postId,
                "channelId" to channelId,
                "authorId" to uid,
                "authorName" to authorName,
                "text" to text.trim(),
                "reactions" to emptyMap<String, Int>(),
                "createdAt" to FieldValue.serverTimestamp()
            )
            mediaUrl?.takeIf { it.isNotBlank() }?.let { payload["mediaUrl"] = it }

            db.collection("channels").document(channelId)
                .collection("posts").document(postId)
                .set(payload).await()
            Result.success(postId)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteChannelPost(channelId: String, postId: String): Result<Unit> {
        val path = "channels/$channelId/posts/$postId"
        return try {
            db.collection("channels").document(channelId)
                .collection("posts").document(postId)
                .delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun reactToPost(
        channelId: String,
        postId: String,
        currentReactions: Map<String, Int>,
        emoji: String
    ): Result<Unit> {
        val path = "channels/$channelId/posts/$postId"
        return try {
            val newReactions = currentReactions.toMutableMap()
            val currentCount = newReactions[emoji] ?: 0
            newReactions[emoji] = currentCount + 1
            db.collection("channels").document(channelId)
                .collection("posts").document(postId)
                .update("reactions", newReactions).await()
            Result.success(Unit)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ==========================================
    // 3. Communities (WhatsApp-style Communities)
    // ==========================================

    fun observeCommunities(): Flow<List<Community>> {
        val path = "communities"
        return db.collection("communities")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { it.toObjects(Community::class.java) }
            .catch { error ->
                if (error is Exception) handleFirestoreError(error, OperationType.LIST, path)
                emit(emptyList())
            }
    }

    suspend fun createCommunity(
        name: String,
        description: String?,
        iconUrl: String?,
        subgroupChatIds: List<String>,
        announcementsChatId: String? = null
    ): Result<String> {
        val uid = requireUserId()
        val cleanName = name.trim().take(100)
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("Community name cannot be empty."))
        }
        val cleanDesc = description?.trim()?.takeIf { it.isNotBlank() }?.take(500)
        val cleanSubgroups = subgroupChatIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(100)
        val cleanAnnouncementsId = announcementsChatId?.trim()?.takeIf { it.isNotBlank() }?.take(128)
        val communityId = UUID.randomUUID().toString()
        val inviteCode = InviteRepository.generateInviteCode("COM")
        val path = "communities/$communityId"
        return try {
            val payload = mutableMapOf<String, Any>(
                "id" to communityId,
                "name" to cleanName,
                "inviteCode" to inviteCode,
                "creatorId" to uid,
                "adminIds" to listOf(uid),
                "memberIds" to listOf(uid),
                "subgroupChatIds" to cleanSubgroups,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            cleanDesc?.let { payload["description"] = it }
            iconUrl?.trim()?.takeIf { it.isNotBlank() && it.length <= 500_000 }?.let {
                payload["iconUrl"] = it
            }
            cleanAnnouncementsId?.let { payload["announcementsChatId"] = it }

            db.collection("communities").document(communityId).set(payload).await()
            runCatching {
                InviteRepository.createInviteDocument(
                    db = db,
                    code = inviteCode,
                    targetType = "community",
                    targetId = communityId,
                    targetName = cleanName,
                    targetDescription = cleanDesc,
                    creatorId = uid
                )
            }
            Result.success(communityId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun joinCommunity(communityId: String): Result<Unit> {
        val uid = requireUserId()
        val path = "communities/$communityId"
        return try {
            val docRef = db.collection("communities").document(communityId)
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                return Result.failure(IllegalArgumentException("Community not found."))
            }
            docRef.update(
                mapOf(
                    "memberIds" to FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val subgroupIds = (snapshot.get("subgroupChatIds") as? List<*>)
                ?.filterIsInstance<String>()
                .orEmpty()
            val announcementsId = snapshot.getString("announcementsChatId")?.takeIf { it.isNotBlank() }
            val linkedRoomIds = (subgroupIds + listOfNotNull(announcementsId))
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()

            for (roomId in linkedRoomIds) {
                runCatching {
                    db.collection("chatRooms").document(roomId).update(
                        mapOf(
                            "memberIds" to FieldValue.arrayUnion(uid),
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

    suspend fun addSubgroupToCommunity(communityId: String, chatRoomId: String): Result<Unit> {
        requireUserId()
        val path = "communities/$communityId"
        val cleanRoomId = chatRoomId.trim()
        if (cleanRoomId.isBlank()) return Result.success(Unit)
        return try {
            db.collection("communities").document(communityId).update(
                mapOf(
                    "subgroupChatIds" to FieldValue.arrayUnion(cleanRoomId),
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

    suspend fun setChannelAdminRole(
        channelId: String,
        targetUserId: String,
        makeAdmin: Boolean
    ): Result<Unit> {
        val uid = requireUserId()
        val path = "channels/$channelId"
        return try {
            val docRef = db.collection("channels").document(channelId)
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                return Result.failure(IllegalArgumentException("Channel not found."))
            }
            val creatorId = snapshot.getString("creatorId").orEmpty()
            val adminIds = (snapshot.get("adminIds") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
            val subscriberIds = (snapshot.get("subscriberIds") as? List<*>)?.filterIsInstance<String>() ?: emptyList()

            val callerIsAdmin = uid == creatorId || adminIds.contains(uid)
            if (!callerIsAdmin) {
                return Result.failure(IllegalStateException("Only channel admins can manage admin roles."))
            }
            if (!makeAdmin && targetUserId == creatorId) {
                return Result.failure(IllegalStateException("Channel creator cannot be demoted from admin."))
            }

            val updatedAdmins = if (makeAdmin) {
                (adminIds + targetUserId + creatorId).filter { it.isNotBlank() }.distinct()
            } else {
                (adminIds.filterNot { it == targetUserId } + creatorId).filter { it.isNotBlank() }.distinct()
            }
            val updatedSubscribers = if (makeAdmin && !subscriberIds.contains(targetUserId)) {
                subscriberIds + targetUserId
            } else {
                subscriberIds
            }

            docRef.update(
                mapOf(
                    "adminIds" to updatedAdmins,
                    "subscriberIds" to updatedSubscribers,
                    "followerCount" to updatedSubscribers.size,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setCommunityAdminRole(
        communityId: String,
        targetUserId: String,
        makeAdmin: Boolean
    ): Result<Unit> {
        val uid = requireUserId()
        val path = "communities/$communityId"
        return try {
            val docRef = db.collection("communities").document(communityId)
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                return Result.failure(IllegalArgumentException("Community not found."))
            }
            val creatorId = snapshot.getString("creatorId").orEmpty()
            val adminIds = (snapshot.get("adminIds") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
            val memberIds = (snapshot.get("memberIds") as? List<*>)?.filterIsInstance<String>() ?: emptyList()

            val callerIsAdmin = uid == creatorId || adminIds.contains(uid)
            if (!callerIsAdmin) {
                return Result.failure(IllegalStateException("Only community admins can manage admin roles."))
            }
            if (!makeAdmin && targetUserId == creatorId) {
                return Result.failure(IllegalStateException("Community creator cannot be demoted from admin."))
            }

            val updatedAdmins = if (makeAdmin) {
                (adminIds + targetUserId + creatorId).filter { it.isNotBlank() }.distinct()
            } else {
                (adminIds.filterNot { it == targetUserId } + creatorId).filter { it.isNotBlank() }.distinct()
            }
            val updatedMembers = if (makeAdmin && !memberIds.contains(targetUserId)) {
                memberIds + targetUserId
            } else {
                memberIds
            }

            docRef.update(
                mapOf(
                    "adminIds" to updatedAdmins,
                    "memberIds" to updatedMembers,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCommunityIcon(communityId: String, iconUrl: String?): Result<Unit> {
        val uid = requireUserId()
        val path = "communities/$communityId"
        return try {
            val docRef = db.collection("communities").document(communityId)
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                return Result.failure(IllegalArgumentException("Community not found."))
            }
            val creatorId = snapshot.getString("creatorId").orEmpty()
            val adminIds = (snapshot.get("adminIds") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
            if (uid != creatorId && !adminIds.contains(uid)) {
                return Result.failure(IllegalStateException("Only community admins can update the community icon."))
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

    suspend fun updateCommunitySettings(
        communityId: String,
        name: String,
        description: String?
    ): Result<Unit> {
        val uid = requireUserId()
        val cleanName = name.trim().take(100)
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("Community name cannot be empty."))
        }
        val cleanDesc = description?.trim()?.takeIf { it.isNotBlank() }?.take(500)
        val path = "communities/$communityId"
        return try {
            val docRef = db.collection("communities").document(communityId)
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                return Result.failure(IllegalArgumentException("Community not found."))
            }
            val creatorId = snapshot.getString("creatorId").orEmpty()
            val adminIds = (snapshot.get("adminIds") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
            if (uid != creatorId && !adminIds.contains(uid)) {
                return Result.failure(IllegalStateException("Only community admins can update community settings."))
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
}
