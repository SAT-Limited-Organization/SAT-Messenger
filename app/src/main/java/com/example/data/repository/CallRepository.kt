package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.CallCandidate
import com.example.data.model.CallSession
import com.example.data.model.CallStatus
import com.example.data.model.CallType
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class CallRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before using calling.")
    }

    fun observeUserCalls(userId: String): Flow<List<CallSession>> {
        if (userId.isBlank()) return kotlinx.coroutines.flow.flowOf(emptyList())
        val path = "calls"
        return db.collection(path)
            .whereArrayContains("participantIds", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        CallSession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )?.let { session ->
                        if (session.id.isBlank()) session.copy(id = doc.id) else session
                    }
                }.sortedByDescending { session ->
                    session.startedAt?.toDate()?.time
                        ?: session.createdAt?.toDate()?.time
                        ?: 0L
                }
            }
            .catch { error ->
                if (error is Exception) handleFirestoreError(error, OperationType.LIST, path)
                emit(emptyList())
            }
    }

    fun observeCall(callId: String): Flow<CallSession?> {
        if (callId.isBlank()) return kotlinx.coroutines.flow.flowOf(null)
        val path = "calls/$callId"
        return db.collection("calls").document(callId)
            .snapshots()
            .map { doc ->
                if (!doc.exists()) {
                    null
                } else {
                    doc.toObject(
                        CallSession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )?.let { session ->
                        if (session.id.isBlank()) session.copy(id = doc.id) else session
                    }
                }
            }
            .catch { error ->
                if (error is Exception) handleFirestoreError(error, OperationType.GET, path)
                emit(null)
            }
    }

    fun observeIceCandidates(callId: String, userId: String): Flow<List<CallCandidate>> {
        if (callId.isBlank() || userId.isBlank()) return kotlinx.coroutines.flow.flowOf(emptyList())
        val path = "calls/$callId/candidates"
        return db.collection("calls").document(callId)
            .collection("candidates")
            .whereArrayContains("participantIds", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        CallCandidate::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
            }
            .catch { error ->
                if (error is Exception) handleFirestoreError(error, OperationType.LIST, path)
                emit(emptyList())
            }
    }

    suspend fun startCall(
        calleeId: String,
        calleeName: String,
        calleeAvatarUrl: String?,
        callerName: String,
        callerAvatarUrl: String?,
        callType: CallType,
        chatId: String? = null
    ): Result<CallSession> {
        val callerId = requireUserId()
        if (calleeId.isBlank() || calleeId == callerId) {
            return Result.failure(IllegalArgumentException("Choose another SAT Messenger user to call."))
        }
        val callId = UUID.randomUUID().toString()
        val path = "calls/$callId"
        val safeCallerName = callerName.trim().ifBlank { "SAT Member" }.take(100)
        val safeCalleeName = calleeName.trim().ifBlank { "Colleague" }.take(100)
        val participants = listOf(callerId, calleeId)
        val initialVideoDisabled = if (callType == CallType.AUDIO) participants else emptyList()

        return try {
            val payload = mutableMapOf<String, Any>(
                "id" to callId,
                "callerId" to callerId,
                "callerName" to safeCallerName,
                "calleeId" to calleeId,
                "calleeName" to safeCalleeName,
                "participantIds" to participants,
                "callType" to callType.raw,
                "status" to CallStatus.RINGING.raw,
                "mutedParticipantIds" to emptyList<String>(),
                "videoDisabledParticipantIds" to initialVideoDisabled,
                "durationSeconds" to 0,
                "startedAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            chatId?.trim()?.takeIf { it.isNotBlank() && it.length <= 128 }?.let {
                payload["chatId"] = it
            }
            callerAvatarUrl?.trim()?.takeIf { it.isNotBlank() && it.length <= 500_000 }?.let {
                payload["callerAvatarUrl"] = it
            }
            calleeAvatarUrl?.trim()?.takeIf { it.isNotBlank() && it.length <= 500_000 }?.let {
                payload["calleeAvatarUrl"] = it
            }

            db.collection("calls").document(callId).set(payload).await()
            Result.success(
                CallSession(
                    id = callId,
                    chatId = chatId,
                    callerId = callerId,
                    callerName = safeCallerName,
                    callerAvatarUrl = callerAvatarUrl?.takeIf { it.length <= 500_000 },
                    calleeId = calleeId,
                    calleeName = safeCalleeName,
                    calleeAvatarUrl = calleeAvatarUrl?.takeIf { it.length <= 500_000 },
                    participantIds = participants,
                    callType = callType.raw,
                    status = CallStatus.RINGING.raw,
                    videoDisabledParticipantIds = initialVideoDisabled
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun startGroupOrCommunityCall(
        targetId: String,
        targetTitle: String,
        targetAvatarUrl: String?,
        participantIds: List<String>,
        callerName: String,
        callerAvatarUrl: String?,
        callType: CallType,
        callScope: String,
        chatId: String? = null,
        communityId: String? = null
    ): Result<CallSession> {
        val callerId = requireUserId()
        val cleanScope = if (callScope.equals("community", ignoreCase = true)) "community" else "group"
        val safeTargetId = targetId.trim().let { raw ->
            when {
                raw.isBlank() || raw == callerId -> "${cleanScope}_$callerId"
                else -> raw.take(128)
            }
        }
        val callId = UUID.randomUUID().toString()
        val path = "calls/$callId"
        val safeCallerName = callerName.trim().ifBlank { "SAT Member" }.take(100)
        val safeTitle = targetTitle.trim()
            .ifBlank { if (cleanScope == "community") "Community Call" else "Group Call" }
            .take(100)
        val allParticipants = (participantIds.map { it.trim() }.filter { it.isNotBlank() } + callerId)
            .distinct()
            .take(100)
        val initialVideoDisabled = if (callType == CallType.AUDIO) listOf(callerId) else emptyList()

        return try {
            val payload = mutableMapOf<String, Any>(
                "id" to callId,
                "callScope" to cleanScope,
                "groupTitle" to safeTitle.take(120),
                "callerId" to callerId,
                "callerName" to safeCallerName,
                "calleeId" to safeTargetId,
                "calleeName" to safeTitle,
                "participantIds" to allParticipants,
                "activeParticipantIds" to listOf(callerId),
                "declinedParticipantIds" to emptyList<String>(),
                "callType" to callType.raw,
                "status" to CallStatus.RINGING.raw,
                "mutedParticipantIds" to emptyList<String>(),
                "videoDisabledParticipantIds" to initialVideoDisabled,
                "durationSeconds" to 0,
                "startedAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            chatId?.trim()?.takeIf { it.isNotBlank() && it.length <= 128 }?.let {
                payload["chatId"] = it
            }
            communityId?.trim()?.takeIf { it.isNotBlank() && it.length <= 128 }?.let {
                payload["communityId"] = it
            }
            callerAvatarUrl?.trim()?.takeIf { it.isNotBlank() && it.length <= 500_000 }?.let {
                payload["callerAvatarUrl"] = it
            }
            targetAvatarUrl?.trim()?.takeIf { it.isNotBlank() && it.length <= 500_000 }?.let {
                payload["calleeAvatarUrl"] = it
            }

            db.collection("calls").document(callId).set(payload).await()
            Result.success(
                CallSession(
                    id = callId,
                    chatId = chatId,
                    callScope = cleanScope,
                    groupTitle = safeTitle.take(120),
                    communityId = communityId,
                    callerId = callerId,
                    callerName = safeCallerName,
                    callerAvatarUrl = callerAvatarUrl?.takeIf { it.length <= 500_000 },
                    calleeId = safeTargetId,
                    calleeName = safeTitle,
                    calleeAvatarUrl = targetAvatarUrl?.takeIf { it.length <= 500_000 },
                    participantIds = allParticipants,
                    activeParticipantIds = listOf(callerId),
                    declinedParticipantIds = emptyList(),
                    callType = callType.raw,
                    status = CallStatus.RINGING.raw,
                    videoDisabledParticipantIds = initialVideoDisabled
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateOfferSdp(callId: String, offerSdp: String): Result<Unit> {
        val path = "calls/$callId"
        val cleanSdp = offerSdp.take(100_000)
        if (cleanSdp.isBlank()) return Result.success(Unit)
        return try {
            db.collection("calls").document(callId).update(
                mapOf(
                    "offerSdp" to cleanSdp,
                    "offerType" to "offer",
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

    suspend fun acceptCall(callId: String, answerSdp: String? = null): Result<Unit> {
        val path = "calls/$callId"
        return try {
            val updates = mutableMapOf<String, Any>(
                "status" to CallStatus.ACTIVE.raw,
                "answeredAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            answerSdp?.trim()?.takeIf { it.isNotBlank() && it.length <= 100_000 }?.let { sdp ->
                updates["answerSdp"] = sdp
                updates["answerType"] = "answer"
            }
            db.collection("calls").document(callId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinGroupCall(callId: String, answerSdp: String? = null): Result<Unit> {
        val uid = requireUserId()
        val path = "calls/$callId"
        return try {
            val updates = mutableMapOf<String, Any>(
                "status" to CallStatus.ACTIVE.raw,
                "activeParticipantIds" to FieldValue.arrayUnion(uid),
                "declinedParticipantIds" to FieldValue.arrayRemove(uid),
                "answeredAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            answerSdp?.trim()?.takeIf { it.isNotBlank() && it.length <= 100_000 }?.let { sdp ->
                updates["answerSdp"] = sdp
                updates["answerType"] = "answer"
            }
            db.collection("calls").document(callId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun declineCall(callId: String): Result<Unit> {
        val uid = requireUserId()
        val path = "calls/$callId"
        return try {
            db.collection("calls").document(callId).update(
                mapOf(
                    "status" to CallStatus.DECLINED.raw,
                    "endedBy" to uid,
                    "endedAt" to FieldValue.serverTimestamp(),
                    "durationSeconds" to 0,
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

    suspend fun declineGroupCall(callId: String): Result<Unit> {
        val uid = requireUserId()
        val path = "calls/$callId"
        return try {
            db.collection("calls").document(callId).update(
                mapOf(
                    "declinedParticipantIds" to FieldValue.arrayUnion(uid),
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

    suspend fun leaveOrEndGroupCall(
        callId: String,
        call: CallSession,
        durationSeconds: Int = 0
    ): Result<Unit> {
        val uid = requireUserId()
        val path = "calls/$callId"
        val remainingActive = call.activeParticipantIds.filterNot { it == uid }
        val status = call.resolvedStatus()
        val shouldEndForEveryone =
            (status == CallStatus.RINGING && call.callerId == uid) || remainingActive.isEmpty()

        return try {
            if (shouldEndForEveryone) {
                val finalStatus = if (status == CallStatus.RINGING) {
                    CallStatus.MISSED.raw
                } else {
                    CallStatus.ENDED.raw
                }
                val updates = mutableMapOf<String, Any>(
                    "status" to finalStatus,
                    "endedBy" to uid,
                    "endedAt" to FieldValue.serverTimestamp(),
                    "durationSeconds" to durationSeconds.coerceIn(0, 86400),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (status != CallStatus.RINGING) {
                    updates["activeParticipantIds"] = emptyList<String>()
                }
                db.collection("calls").document(callId).update(updates).await()
            } else {
                db.collection("calls").document(callId).update(
                    mapOf(
                        "activeParticipantIds" to FieldValue.arrayRemove(uid),
                        "mutedParticipantIds" to FieldValue.arrayRemove(uid),
                        "videoDisabledParticipantIds" to FieldValue.arrayRemove(uid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun endCall(
        callId: String,
        finalStatus: CallStatus = CallStatus.ENDED,
        durationSeconds: Int = 0
    ): Result<Unit> {
        val uid = requireUserId()
        val path = "calls/$callId"
        val resolvedStatus = when (finalStatus) {
            CallStatus.MISSED -> CallStatus.MISSED
            CallStatus.DECLINED -> CallStatus.DECLINED
            else -> CallStatus.ENDED
        }
        return try {
            db.collection("calls").document(callId).update(
                mapOf(
                    "status" to resolvedStatus.raw,
                    "endedBy" to uid,
                    "endedAt" to FieldValue.serverTimestamp(),
                    "durationSeconds" to durationSeconds.coerceIn(0, 86400),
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

    suspend fun setParticipantMediaState(
        callId: String,
        isMuted: Boolean? = null,
        isVideoDisabled: Boolean? = null
    ): Result<Unit> {
        val uid = requireUserId()
        val path = "calls/$callId"
        return try {
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isMuted != null) {
                updates["mutedParticipantIds"] =
                    if (isMuted) FieldValue.arrayUnion(uid) else FieldValue.arrayRemove(uid)
            }
            if (isVideoDisabled != null) {
                updates["videoDisabledParticipantIds"] =
                    if (isVideoDisabled) FieldValue.arrayUnion(uid) else FieldValue.arrayRemove(uid)
            }
            db.collection("calls").document(callId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addIceCandidate(
        callId: String,
        role: String,
        sdpMid: String,
        sdpMLineIndex: Int,
        candidate: String,
        participantIds: List<String>
    ): Result<Unit> {
        val uid = requireUserId()
        if (candidate.isBlank() || candidate.length > 4096) return Result.success(Unit)
        val candidateId = UUID.randomUUID().toString()
        val path = "calls/$callId/candidates/$candidateId"
        val resolvedRole = if (role == "callee") "callee" else "caller"
        val resolvedParticipants = (participantIds + uid).distinct()
        return try {
            val payload = mapOf(
                "id" to candidateId,
                "callId" to callId,
                "senderId" to uid,
                "role" to resolvedRole,
                "sdpMid" to sdpMid.take(64),
                "sdpMLineIndex" to sdpMLineIndex.coerceIn(0, 100),
                "candidate" to candidate,
                "participantIds" to resolvedParticipants,
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("calls").document(callId)
                .collection("candidates").document(candidateId)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCallHistoryEntry(callId: String): Result<Unit> {
        val uid = requireUserId()
        val path = "calls/$callId"
        return try {
            val candidatesSnapshot = db.collection("calls").document(callId)
                .collection("candidates")
                .whereArrayContains("participantIds", uid)
                .get()
                .await()
            for (doc in candidatesSnapshot.documents) {
                runCatching { doc.reference.delete().await() }
            }
            db.collection("calls").document(callId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
