package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.R
import com.example.data.model.AvailabilityStatus
import com.example.data.model.BlockedUser
import com.example.data.model.ContactEntry
import com.example.data.model.CustomSticker
import com.example.data.model.FriendRequest
import com.example.data.model.PrivacySettings
import com.example.data.model.Report
import com.example.data.model.UserProfile
import com.example.util.UserSearchMatcher
import com.example.util.UsernameChangeEvaluation
import com.example.util.UsernamePolicy
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class DirectorySyncEvent(
    val users: List<UserProfile>,
    val isFromCache: Boolean,
    val errorMessage: String? = null
)

class UserRepository(
    private val db: FirebaseFirestore,
    private val appContext: Context? = null
) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        context.applicationContext
    )

    private val auth = Firebase.auth

    private val cachePrefs: SharedPreferences? by lazy {
        appContext?.getSharedPreferences(DIRECTORY_CACHE_PREFS, Context.MODE_PRIVATE)
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be authenticated before performing user actions.")
    }

    suspend fun ensureProfileSynced(profile: UserProfile): Result<Unit> {
        val uid = requireUserId()
        val path = "users/$uid"
        val userDoc = db.collection("users").document(uid)
        return try {
            val existingSnapshot = try {
                userDoc.get(Source.SERVER).await()
            } catch (_: Exception) {
                userDoc.get().await()
            }
            val primaryUsername = profile.resolvedPrimaryUsername
            val safeName = profile.displayName.trim()
                .ifBlank { primaryUsername.ifBlank { "SAT Member" } }
                .take(100)
            if (!existingSnapshot.exists()) {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to profile.email,
                    "primaryUsername" to primaryUsername,
                    "availabilityStatus" to profile.availabilityStatus,
                    "isOnline" to true,
                    "lastSeen" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                profile.phoneNumber?.let { payload["phoneNumber"] = it }
                profile.avatarUrl?.let { payload["avatarUrl"] = it }
                profile.statusMessage?.let { payload["statusMessage"] = it }
                userDoc.set(payload).await()
            } else {
                val existingStatus = existingSnapshot.getString("availabilityStatus")
                val nextStatus = if (existingStatus == AvailabilityStatus.OFFLINE.label || existingStatus.isNullOrBlank()) {
                    AvailabilityStatus.AVAILABLE.label
                } else {
                    existingStatus
                }
                val updates = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "isOnline" to true,
                    "availabilityStatus" to nextStatus,
                    "lastSeen" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (existingSnapshot.getString("displayName").isNullOrBlank()) {
                    updates["displayName"] = safeName
                }
                if (existingSnapshot.getString("email").isNullOrBlank() && profile.email.isNotBlank()) {
                    updates["email"] = profile.email
                }
                if (existingSnapshot.getString("primaryUsername").isNullOrBlank() && primaryUsername.isNotBlank()) {
                    updates["primaryUsername"] = primaryUsername
                }
                if (existingSnapshot.getString("avatarUrl").isNullOrBlank() && !profile.avatarUrl.isNullOrBlank()) {
                    updates["avatarUrl"] = profile.avatarUrl
                }
                userDoc.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveProfile(profile: UserProfile): Result<Unit> {
        val uid = requireUserId()
        val path = "users/$uid"
        val userDoc = db.collection("users").document(uid)
        return try {
            val existingSnapshot = try {
                userDoc.get(Source.SERVER).await()
            } catch (_: Exception) {
                userDoc.get().await()
            }
            val primaryUsername = profile.resolvedPrimaryUsername
            val safeName = profile.displayName.trim()
                .ifBlank { primaryUsername.ifBlank { "SAT Member" } }
                .take(100)
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "displayName" to safeName,
                "email" to profile.email,
                "primaryUsername" to primaryUsername,
                "availabilityStatus" to profile.availabilityStatus,
                "isOnline" to profile.isOnline,
                "lastSeen" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            profile.phoneNumber?.let { payload["phoneNumber"] = it }
            profile.avatarUrl?.let { payload["avatarUrl"] = it }
            profile.statusMessage?.let { payload["statusMessage"] = it }
            profile.secondaryUsername?.takeIf { it.isNotBlank() }?.let {
                payload["secondaryUsername"] = it
                payload["secondaryUsernameLower"] = it.lowercase()
            }
            profile.secondaryUsernameDayKey?.let { payload["secondaryUsernameDayKey"] = it }
            if (profile.secondaryUsernameChangesInDay > 0) {
                payload["secondaryUsernameChangesInDay"] = profile.secondaryUsernameChangesInDay
            }
            profile.secondaryUsernameLastChangedAtMs?.let {
                payload["secondaryUsernameLastChangedAtMs"] = it
            }

            if (!existingSnapshot.exists()) {
                payload["createdAt"] = FieldValue.serverTimestamp()
                userDoc.set(payload).await()
            } else {
                userDoc.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun checkSecondaryUsernameAvailability(candidateRaw: String): Result<Boolean> {
        val uid = requireUserId()
        val normalized = UsernamePolicy.normalize(candidateRaw)
        if (!UsernamePolicy.isValidFormat(normalized)) {
            return Result.failure(
                IllegalArgumentException("Username must be 3–30 characters using letters, numbers, '.' or '_' (no '..').")
            )
        }
        val lower = normalized.lowercase()
        val path = "usernames/$lower"
        return try {
            val reservationDoc = db.collection("usernames").document(lower)
            val reservationSnap = try {
                reservationDoc.get(Source.SERVER).await()
            } catch (_: Exception) {
                reservationDoc.get().await()
            }
            if (reservationSnap.exists()) {
                val ownerId = reservationSnap.getString("userId")
                if (!ownerId.isNullOrBlank() && ownerId != uid) {
                    return Result.success(false)
                }
            }
            val legacyConflicts = try {
                db.collection("users")
                    .whereEqualTo("secondaryUsernameLower", lower)
                    .get(Source.SERVER)
                    .await()
            } catch (_: Exception) {
                db.collection("users")
                    .whereEqualTo("secondaryUsernameLower", lower)
                    .get()
                    .await()
            }
            val claimedByOther = legacyConflicts.toObjects(UserProfile::class.java)
                .any { it.userId.isNotBlank() && it.userId != uid }
            Result.success(!claimedByOther)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun updateSecondaryUsername(
        candidateRaw: String,
        nowMs: Long = System.currentTimeMillis()
    ): Result<UsernameChangeEvaluation.Allowed> {
        val uid = requireUserId()
        val path = "users/$uid"
        val userDoc = db.collection("users").document(uid)
        return try {
            var snapshot = try {
                userDoc.get(Source.SERVER).await()
            } catch (_: Exception) {
                userDoc.get().await()
            }
            if (!snapshot.exists() || snapshot.toObject(UserProfile::class.java) == null) {
                val authUser = auth.currentUser
                val email = authUser?.email.orEmpty()
                val displayName = authUser?.displayName?.takeIf { it.isNotBlank() }
                    ?: email.substringBefore("@").takeIf { it.isNotBlank() }
                    ?: "SAT Member"
                ensureProfileSynced(
                    UserProfile(
                        userId = uid,
                        displayName = displayName,
                        email = email,
                        avatarUrl = authUser?.photoUrl?.toString(),
                        availabilityStatus = AvailabilityStatus.AVAILABLE.label,
                        isOnline = true
                    )
                ).getOrThrow()
                snapshot = userDoc.get().await()
            }

            val currentProfile = snapshot.toObject(UserProfile::class.java)
                ?: return Result.failure(IllegalStateException("Could not load user profile."))

            val normalized = UsernamePolicy.normalize(candidateRaw)
            val lower = normalized.lowercase()

            // Early policy validation before hitting transactions
            val legacyConflictDocs = try {
                db.collection("users")
                    .whereEqualTo("secondaryUsernameLower", lower)
                    .get(Source.SERVER)
                    .await()
            } catch (_: Exception) {
                db.collection("users")
                    .whereEqualTo("secondaryUsernameLower", lower)
                    .get()
                    .await()
            }
            val otherClaimedUsers = legacyConflictDocs.toObjects(UserProfile::class.java)

            when (val preEval = UsernamePolicy.evaluateChange(currentProfile, candidateRaw, nowMs, otherClaimedUsers)) {
                is UsernameChangeEvaluation.Rejected -> {
                    return Result.failure(IllegalArgumentException(preEval.reason))
                }
                is UsernameChangeEvaluation.Allowed -> Unit
            }

            val newUsernameDoc = db.collection("usernames").document(lower)
            val evaluation = db.runTransaction { transaction ->
                val userSnap = transaction.get(userDoc)
                val txProfile = userSnap.toObject(UserProfile::class.java)
                    ?: throw IllegalStateException("Profile not synced yet.")
                val newReservationSnap = transaction.get(newUsernameDoc)
                val oldLower = txProfile.secondaryUsernameLower?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
                    ?: txProfile.secondaryUsername?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
                val oldUsernameDoc = if (oldLower != null && oldLower != lower) {
                    db.collection("usernames").document(oldLower)
                } else {
                    null
                }
                val oldReservationSnap = oldUsernameDoc?.let { transaction.get(it) }

                val eval = when (val result = UsernamePolicy.evaluateChange(txProfile, candidateRaw, nowMs, otherClaimedUsers)) {
                    is UsernameChangeEvaluation.Rejected -> throw IllegalArgumentException(result.reason)
                    is UsernameChangeEvaluation.Allowed -> result
                }

                if (newReservationSnap.exists()) {
                    val ownerId = newReservationSnap.getString("userId")
                    if (!ownerId.isNullOrBlank() && ownerId != uid) {
                        throw IllegalArgumentException("@${eval.normalizedUsername} is already taken. Choose an unpicked username.")
                    }
                }

                if (oldUsernameDoc != null &&
                    oldReservationSnap != null &&
                    oldReservationSnap.exists() &&
                    oldReservationSnap.getString("userId") == uid
                ) {
                    transaction.delete(oldUsernameDoc)
                }

                if (newReservationSnap.exists()) {
                    transaction.update(
                        newUsernameDoc,
                        mapOf(
                            "username" to eval.normalizedUsername,
                            "usernameLower" to eval.normalizedLower,
                            "userId" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    transaction.set(
                        newUsernameDoc,
                        mapOf(
                            "username" to eval.normalizedUsername,
                            "usernameLower" to eval.normalizedLower,
                            "userId" to uid,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                val updates = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "secondaryUsername" to eval.normalizedUsername,
                    "secondaryUsernameLower" to eval.normalizedLower,
                    "secondaryUsernameDayKey" to eval.nextDayKey,
                    "secondaryUsernameChangesInDay" to eval.nextChangesInDay,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                eval.nextLastChangedAtMs?.let {
                    updates["secondaryUsernameLastChangedAtMs"] = it
                }
                transaction.update(userDoc, updates)
                eval
            }.await()

            Result.success(evaluation)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            val friendly = if (e.code == FirebaseFirestoreException.Code.UNAVAILABLE) {
                IllegalStateException("Connect to the internet to verify and claim a unique secondary username.", e)
            } else {
                e
            }
            Result.failure(friendly)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun clearSecondaryUsername(): Result<Unit> {
        val uid = requireUserId()
        val path = "users/$uid"
        val userDoc = db.collection("users").document(uid)
        return try {
            db.runTransaction { transaction ->
                val userSnap = transaction.get(userDoc)
                if (!userSnap.exists()) return@runTransaction
                val oldLower = userSnap.getString("secondaryUsernameLower")?.trim()?.lowercase()
                    ?.takeIf { it.isNotBlank() }
                    ?: userSnap.getString("secondaryUsername")?.trim()?.lowercase()
                        ?.takeIf { it.isNotBlank() }
                val oldUsernameDoc = oldLower?.let { db.collection("usernames").document(it) }
                val oldReservationSnap = oldUsernameDoc?.let { transaction.get(it) }

                if (oldUsernameDoc != null &&
                    oldReservationSnap != null &&
                    oldReservationSnap.exists() &&
                    oldReservationSnap.getString("userId") == uid
                ) {
                    transaction.delete(oldUsernameDoc)
                }

                transaction.update(
                    userDoc,
                    mapOf(
                        "secondaryUsername" to FieldValue.delete(),
                        "secondaryUsernameLower" to FieldValue.delete(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> {
        val path = "users/$userId"
        return db.collection("users").document(userId)
            .snapshots(MetadataChanges.INCLUDE)
            .map { it.toObject(UserProfile::class.java) }
            .catch { error ->
                if (error is Exception) handleFirestoreError(error, OperationType.GET, path)
                emit(null)
            }
    }

    suspend fun getUserProfile(userId: String): UserProfile? {
        val path = "users/$userId"
        return try {
            val doc = db.collection("users").document(userId).get().await()
            doc.toObject(UserProfile::class.java)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            null
        }
    }

    fun observeDirectoryUsers(): Flow<DirectorySyncEvent> {
        val path = "users"
        return db.collection("users")
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                val list = snapshot.toObjects(UserProfile::class.java)
                    .filter { it.userId.isNotBlank() }
                if (!snapshot.metadata.isFromCache && list.isNotEmpty()) {
                    auth.currentUser?.uid?.let { uid ->
                        saveCachedDirectoryUsers(uid, list)
                    }
                }
                DirectorySyncEvent(
                    users = list,
                    isFromCache = snapshot.metadata.isFromCache,
                    errorMessage = null
                )
            }
            .retryWhen { cause, attempt ->
                if (cause is CancellationException) throw cause
                if (cause is Exception) {
                    handleFirestoreError(cause, OperationType.LIST, path)
                }
                if (attempt < 5) {
                    delay(1500L * (attempt + 1))
                    true
                } else {
                    false
                }
            }
            .catch { error ->
                if (error is Exception) handleFirestoreError(error, OperationType.LIST, path)
                val cached = auth.currentUser?.uid?.let { loadCachedDirectoryUsers(it) }.orEmpty()
                emit(
                    DirectorySyncEvent(
                        users = cached,
                        isFromCache = true,
                        errorMessage = error.localizedMessage ?: "Unable to sync directory right now."
                    )
                )
            }
    }

    fun searchUsers(query: String): Flow<List<UserProfile>> {
        val trimmed = query.trim()
        return observeDirectoryUsers()
            .map { event ->
                val baseList = if (event.users.isNotEmpty()) {
                    event.users
                } else {
                    auth.currentUser?.uid?.let { loadCachedDirectoryUsers(it) }.orEmpty()
                }
                if (trimmed.isBlank()) {
                    baseList
                } else {
                    baseList.filter { user -> UserSearchMatcher.matches(user, trimmed) }
                }
            }
    }

    suspend fun fetchAllDirectoryUsers(preferServer: Boolean = true): List<UserProfile> {
        val path = "users"
        val currentUid = auth.currentUser?.uid
        return try {
            val snapshot = if (preferServer) {
                try {
                    db.collection("users").get(Source.SERVER).await()
                } catch (serverErr: Exception) {
                    if (serverErr is CancellationException) throw serverErr
                    try {
                        db.collection("users").get(Source.CACHE).await()
                    } catch (_: Exception) {
                        throw serverErr
                    }
                }
            } else {
                db.collection("users").get().await()
            }
            val list = snapshot.toObjects(UserProfile::class.java).filter { it.userId.isNotBlank() }
            if (currentUid != null && list.isNotEmpty()) {
                saveCachedDirectoryUsers(currentUid, list)
            }
            if (list.isNotEmpty()) {
                list
            } else {
                currentUid?.let { loadCachedDirectoryUsers(it) }.orEmpty()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            currentUid?.let { loadCachedDirectoryUsers(it) }.orEmpty()
        }
    }

    fun loadCachedDirectoryUsers(currentUserId: String): List<UserProfile> {
        val prefs = cachePrefs ?: return emptyList()
        val raw = prefs.getString("$KEY_CACHED_USERS_PREFIX$currentUserId", null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val uid = obj.optString("userId")
                    if (uid.isBlank()) continue
                    add(
                        UserProfile(
                            userId = uid,
                            displayName = obj.optString("displayName"),
                            email = obj.optString("email"),
                            primaryUsername = obj.optString("primaryUsername"),
                            secondaryUsername = obj.optString("secondaryUsername").takeIf { it.isNotBlank() },
                            secondaryUsernameLower = obj.optString("secondaryUsernameLower").takeIf { it.isNotBlank() },
                            phoneNumber = obj.optString("phoneNumber").takeIf { it.isNotBlank() },
                            avatarUrl = obj.optString("avatarUrl").takeIf { it.isNotBlank() },
                            statusMessage = obj.optString("statusMessage").takeIf { it.isNotBlank() },
                            availabilityStatus = obj.optString("availabilityStatus", AvailabilityStatus.AVAILABLE.label),
                            isOnline = obj.optBoolean("isOnline", false)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveCachedDirectoryUsers(currentUserId: String, users: List<UserProfile>) {
        val prefs = cachePrefs ?: return
        try {
            val array = JSONArray()
            users.filter { it.userId.isNotBlank() }.forEach { user ->
                val obj = JSONObject().apply {
                    put("userId", user.userId)
                    put("displayName", user.displayName)
                    put("email", user.email)
                    put("primaryUsername", user.primaryUsername)
                    user.secondaryUsername?.let { put("secondaryUsername", it) }
                    user.secondaryUsernameLower?.let { put("secondaryUsernameLower", it) }
                    user.phoneNumber?.let { put("phoneNumber", it) }
                    user.avatarUrl?.takeIf { it.length <= 16_000 }?.let { put("avatarUrl", it) }
                    user.statusMessage?.let { put("statusMessage", it) }
                    put("availabilityStatus", user.availabilityStatus)
                    put("isOnline", user.isOnline)
                }
                array.put(obj)
            }
            prefs.edit()
                .putString("$KEY_CACHED_USERS_PREFIX$currentUserId", array.toString())
                .putLong("$KEY_LAST_SYNCED_PREFIX$currentUserId", System.currentTimeMillis())
                .apply()
        } catch (_: Exception) {
        }
    }

    fun getLastDirectorySyncTimeMs(currentUserId: String): Long? {
        val prefs = cachePrefs ?: return null
        val value = prefs.getLong("$KEY_LAST_SYNCED_PREFIX$currentUserId", 0L)
        return value.takeIf { it > 0L }
    }

    suspend fun updateUserProfile(displayName: String, statusMessage: String, phoneNumber: String? = null): Result<Unit> {
        val uid = requireUserId()
        val path = "users/$uid"
        return try {
            val payload = mutableMapOf<String, Any>(
                "displayName" to displayName,
                "statusMessage" to statusMessage,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (phoneNumber != null) {
                payload["phoneNumber"] = phoneNumber
            }
            db.collection("users").document(uid).update(payload).await()
            Result.success(Unit)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfileAvatar(avatarUrl: String?): Result<Unit> {
        val uid = requireUserId()
        val path = "users/$uid"
        return try {
            val cleanUrl = avatarUrl?.trim()?.takeIf { it.isNotBlank() }
            val payload = mapOf<String, Any>(
                "avatarUrl" to (cleanUrl ?: FieldValue.delete()),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateLinkedPhoneNumber(phoneNumber: String?): Result<String?> {
        val uid = requireUserId()
        val path = "users/$uid"
        return try {
            val cleanPhone = phoneNumber?.trim()?.takeIf { it.isNotBlank() }?.take(30)
            val payload = mapOf<String, Any>(
                "phoneNumber" to (cleanPhone ?: FieldValue.delete()),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).update(payload).await()
            Result.success(cleanPhone)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePresence(isOnline: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("No current user"))
        val path = "users/$uid"
        return try {
            val payload = mutableMapOf<String, Any>(
                "isOnline" to isOnline,
                "lastSeen" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAvailabilityStatus(status: AvailabilityStatus): Result<Unit> {
        val uid = requireUserId()
        val path = "users/$uid"
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "availabilityStatus" to status.label,
                    "isOnline" to (status != AvailabilityStatus.OFFLINE),
                    "lastSeen" to FieldValue.serverTimestamp(),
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

    fun observeSavedContacts(userId: String): Flow<List<ContactEntry>> {
        val path = "users/$userId/contacts"
        return db.collection("users").document(userId)
            .collection("contacts")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ContactEntry::class.java)
            }
            .catch { error ->
                if (error is Exception) handleFirestoreError(error, OperationType.LIST, path)
                emit(emptyList())
            }
    }

    suspend fun setContactRelationship(
        targetUserId: String,
        relationship: String = "friend",
        nickname: String? = null
    ): Result<Unit> {
        val uid = requireUserId()
        val path = "users/$uid/contacts/$targetUserId"
        val docRef = db.collection("users").document(uid)
            .collection("contacts").document(targetUserId)
        return try {
            val existing = docRef.get().await()
            val payload = mutableMapOf<String, Any>(
                "contactUserId" to targetUserId,
                "relationship" to relationship,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            nickname?.trim()?.takeIf { it.isNotEmpty() }?.let {
                payload["nickname"] = it.take(80)
            }
            if (!existing.exists()) {
                payload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(payload).await()
            } else {
                docRef.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun removeSavedContact(targetUserId: String): Result<Unit> {
        val uid = requireUserId()
        val path = "users/$uid/contacts/$targetUserId"
        return try {
            db.collection("users").document(uid)
                .collection("contacts").document(targetUserId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ==========================================
    // Friend Requests & Mutual Friendships
    // ==========================================

    fun observeFriendRequests(userId: String): Flow<List<FriendRequest>> {
        val path = "friendRequests"
        return db.collection("friendRequests")
            .whereArrayContains("participantIds", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(FriendRequest::class.java)
                    .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                if (error is Exception) handleFirestoreError(error, OperationType.LIST, path)
                emit(emptyList())
            }
    }

    suspend fun sendFriendRequest(
        targetUser: UserProfile,
        currentProfile: UserProfile
    ): Result<String> {
        val uid = requireUserId()
        if (targetUser.userId.isBlank() || targetUser.userId == uid) {
            return Result.failure(IllegalArgumentException("Cannot send a friend request to yourself."))
        }
        val pairId = FriendRequest.pairId(uid, targetUser.userId)
        val path = "friendRequests/$pairId"
        val docRef = db.collection("friendRequests").document(pairId)
        return try {
            val existing = runCatching { docRef.get().await() }.getOrNull()
            if (existing != null && existing.exists()) {
                val existingReq = existing.toObject(FriendRequest::class.java)
                if (existingReq != null) {
                    when (existingReq.status) {
                        "accepted" -> {
                            runCatching { setContactRelationship(targetUser.userId, "friend") }
                            return Result.success("already_friends")
                        }
                        "pending" -> {
                            // If target already sent us a pending request, accept it immediately!
                            if (existingReq.toUserId == uid) {
                                docRef.update(
                                    mapOf(
                                        "status" to "accepted",
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                ).await()
                                setContactRelationship(targetUser.userId, "friend")
                                return Result.success("accepted")
                            }
                            return Result.success("pending")
                        }
                        "declined" -> {
                            // Allow re-request by resetting status when original sender, or recreating otherwise
                            if (existingReq.fromUserId == uid) {
                                docRef.update(
                                    mapOf(
                                        "status" to "pending",
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                ).await()
                                return Result.success("pending")
                            } else {
                                docRef.delete().await()
                            }
                        }
                    }
                }
            }

            val senderName = currentProfile.username.ifBlank { "SAT Member" }.take(100)
            val receiverName = targetUser.username.ifBlank { "User" }.take(100)
            val payload = mutableMapOf<String, Any>(
                "id" to pairId,
                "fromUserId" to uid,
                "fromUserName" to senderName,
                "toUserId" to targetUser.userId,
                "toUserName" to receiverName,
                "participantIds" to listOf(uid, targetUser.userId),
                "status" to "pending",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            currentProfile.avatarUrl?.takeIf { it.isNotBlank() && it.length <= 500_000 }?.let {
                payload["fromUserAvatarUrl"] = it
            }
            targetUser.avatarUrl?.takeIf { it.isNotBlank() && it.length <= 500_000 }?.let {
                payload["toUserAvatarUrl"] = it
            }
            docRef.set(payload).await()
            Result.success("pending")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun respondToFriendRequest(request: FriendRequest, accept: Boolean): Result<Unit> {
        val uid = requireUserId()
        val requestId = request.id.ifBlank {
            FriendRequest.pairId(request.fromUserId, request.toUserId)
        }
        val path = "friendRequests/$requestId"
        return try {
            val nextStatus = if (accept) "accepted" else "declined"
            db.collection("friendRequests").document(requestId)
                .update(
                    mapOf(
                        "status" to nextStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            if (accept) {
                val otherId = if (request.fromUserId == uid) request.toUserId else request.fromUserId
                if (otherId.isNotBlank()) {
                    setContactRelationship(otherId, "friend")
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

    suspend fun cancelOrRemoveFriend(targetUserId: String): Result<Unit> {
        val uid = requireUserId()
        if (targetUserId.isBlank() || targetUserId == uid) {
            return Result.success(Unit)
        }
        val pairId = FriendRequest.pairId(uid, targetUserId)
        val path = "friendRequests/$pairId"
        return try {
            val docRef = db.collection("friendRequests").document(pairId)
            val snap = runCatching { docRef.get().await() }.getOrNull()
            if (snap != null && snap.exists()) {
                docRef.delete().await()
            }
            try {
                removeSavedContact(targetUserId)
            } catch (_: Exception) {
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePrivacySettings(settings: PrivacySettings): Result<Unit> {
        val uid = requireUserId()
        val path = "users/$uid/settings/privacy"
        return try {
            val payload = mapOf(
                "userId" to uid,
                "readReceipts" to settings.readReceipts,
                "lastSeenVisible" to settings.lastSeenVisible,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid)
                .collection("settings").document("privacy")
                .set(payload).await()
            Result.success(Unit)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveFcmToken(
        token: String,
        appVersion: String = ""
    ): Result<Unit> {
        val trimmedToken = token.trim()
        if (trimmedToken.isBlank()) {
            return Result.failure(IllegalArgumentException("FCM token must not be blank."))
        }
        val uid = requireUserId()
        val path = "users/$uid/settings/fcm"
        return try {
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "token" to trimmedToken,
                "platform" to "android",
                "notificationsEnabled" to true,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (appVersion.isNotBlank()) {
                payload["appVersion"] = appVersion
            }
            db.collection("users").document(uid)
                .collection("settings").document("fcm")
                .set(payload, SetOptions.merge())
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun setFcmNotificationsEnabled(enabled: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val path = "users/$uid/settings/fcm"
        return try {
            db.collection("users").document(uid)
                .collection("settings").document("fcm")
                .set(
                    mapOf(
                        "userId" to uid,
                        "notificationsEnabled" to enabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun disableFcmToken(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val path = "users/$uid/settings/fcm"
        return try {
            db.collection("users").document(uid)
                .collection("settings").document("fcm")
                .set(
                    mapOf(
                        "userId" to uid,
                        "token" to "",
                        "notificationsEnabled" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observePrivacySettings(userId: String): Flow<PrivacySettings> {
        val path = "users/$userId/settings/privacy"
        return db.collection("users").document(userId)
            .collection("settings").document("privacy")
            .snapshots()
            .map { it.toObject(PrivacySettings::class.java) ?: PrivacySettings(userId = userId) }
            .catch { error ->
                if (error is Exception) handleFirestoreError(error, OperationType.GET, path)
                emit(PrivacySettings(userId = userId))
            }
    }

    suspend fun blockUser(targetUserId: String, targetUserName: String): Result<Unit> {
        val uid = requireUserId()
        val path = "users/$uid/blocked/$targetUserId"
        return try {
            val payload = mapOf(
                "blockedUserId" to targetUserId,
                "blockedUserName" to targetUserName,
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid)
                .collection("blocked").document(targetUserId)
                .set(payload).await()
            Result.success(Unit)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun unblockUser(targetUserId: String): Result<Unit> {
        val uid = requireUserId()
        val path = "users/$uid/blocked/$targetUserId"
        return try {
            db.collection("users").document(uid)
                .collection("blocked").document(targetUserId)
                .delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeBlockedUsers(userId: String): Flow<List<BlockedUser>> {
        val path = "users/$userId/blocked"
        return db.collection("users").document(userId)
            .collection("blocked")
            .snapshots()
            .map { it.toObjects(BlockedUser::class.java) }
            .catch { error ->
                if (error is Exception) handleFirestoreError(error, OperationType.LIST, path)
                emit(emptyList())
            }
    }

    suspend fun reportUser(reportedUserId: String, reason: String, details: String): Result<Unit> {
        val uid = requireUserId()
        val reportId = UUID.randomUUID().toString()
        val path = "reports/$reportId"
        return try {
            val payload = mapOf(
                "id" to reportId,
                "reporterId" to uid,
                "reportedUserId" to reportedUserId,
                "reason" to reason,
                "details" to details,
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("reports").document(reportId).set(payload).await()
            Result.success(Unit)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAccount(): Result<Unit> {
        val uid = requireUserId()
        val path = "users/$uid"
        return try {
            val snapshot = try {
                db.collection("users").document(uid).get().await()
            } catch (_: Exception) {
                null
            }
            val reservedLower = snapshot?.getString("secondaryUsernameLower")?.trim()?.lowercase()
                ?.takeIf { it.isNotBlank() }
                ?: snapshot?.getString("secondaryUsername")?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
            if (!reservedLower.isNullOrBlank()) {
                try {
                    val resSnap = db.collection("usernames").document(reservedLower).get().await()
                    if (resSnap.exists() && resSnap.getString("userId") == uid) {
                        db.collection("usernames").document(reservedLower).delete().await()
                    }
                } catch (_: Exception) {
                }
            }
            db.collection("users").document(uid).delete().await()
            cachePrefs?.edit()
                ?.remove("$KEY_CACHED_USERS_PREFIX$uid")
                ?.remove("$KEY_LAST_SYNCED_PREFIX$uid")
                ?.apply()
            auth.currentUser?.delete()?.await()
            Result.success(Unit)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ==========================================
    // Custom & WhatsApp Stickers Vault
    // ==========================================

    fun observeCustomStickers(userId: String): Flow<List<CustomSticker>> {
        val path = "users/$userId/customStickers"
        return db.collection("users").document(userId)
            .collection("customStickers")
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        CustomSticker::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )?.let { parsed ->
                        if (parsed.id.isBlank()) parsed.copy(id = doc.id) else parsed
                    }
                }.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                if (error is Exception) handleFirestoreError(error, OperationType.LIST, path)
                emit(emptyList())
            }
    }

    suspend fun saveCustomSticker(
        label: String,
        imageUrl: String,
        sourceType: String = "whatsapp",
        linkedPhoneNumber: String? = null
    ): Result<CustomSticker> {
        val uid = requireUserId()
        val stickerId = "stk_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val path = "users/$uid/customStickers/$stickerId"
        return try {
            val safeLabel = label.trim().ifBlank { "WhatsApp Sticker" }.take(80)
            val safeSource = if (sourceType in setOf("whatsapp", "device", "share")) sourceType else "whatsapp"
            val cleanPhone = linkedPhoneNumber?.trim()?.takeIf { it.isNotBlank() }?.take(30)
            val payload = hashMapOf<String, Any>(
                "id" to stickerId,
                "userId" to uid,
                "label" to safeLabel,
                "imageUrl" to imageUrl,
                "sourceType" to safeSource,
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (cleanPhone != null) {
                payload["linkedPhoneNumber"] = cleanPhone
            }
            db.collection("users").document(uid)
                .collection("customStickers").document(stickerId)
                .set(payload)
                .await()
            Result.success(
                CustomSticker(
                    id = stickerId,
                    userId = uid,
                    label = safeLabel,
                    imageUrl = imageUrl,
                    sourceType = safeSource,
                    linkedPhoneNumber = cleanPhone
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCustomSticker(stickerId: String): Result<Unit> {
        val uid = requireUserId()
        val path = "users/$uid/customStickers/$stickerId"
        return try {
            db.collection("users").document(uid)
                .collection("customStickers").document(stickerId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private companion object {
        const val DIRECTORY_CACHE_PREFS = "sat_directory_cache_prefs"
        const val KEY_CACHED_USERS_PREFIX = "cached_users_"
        const val KEY_LAST_SYNCED_PREFIX = "last_synced_ms_"
    }
}
