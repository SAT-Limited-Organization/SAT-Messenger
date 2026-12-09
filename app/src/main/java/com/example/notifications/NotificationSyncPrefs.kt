package com.example.notifications

import android.content.Context

/**
 * Shared persistent deduplication, session tracking, and FCM token store used by
 * [com.example.ui.viewmodel.MessengerViewModel], [SatFirebaseMessagingService],
 * [SatBootReceiver], and [BackgroundNotificationWorker] so system notifications work reliably
 * even when the app process is killed or after a device reboot without double-posting alerts.
 */
object NotificationSyncPrefs {

    private const val PREFS_SETTINGS = "sat_notification_prefs"
    private const val KEY_SYSTEM_NOTIFICATIONS_ENABLED = "system_notifications_enabled"
    private const val KEY_BACKGROUND_RUNNING_ENABLED = "background_running_enabled"

    @Volatile
    private var appInForeground: Boolean = false

    private const val PREFS_SYNC = "sat_bg_notifications_sync"
    private const val KEY_MSG_PREFIX = "notified_msgs_"
    private const val KEY_REQ_PREFIX = "notified_reqs_"
    private const val KEY_CALL_PREFIX = "notified_calls_"
    private const val KEY_MSG_SEEDED_PREFIX = "msgs_seeded_"
    private const val KEY_REQ_SEEDED_PREFIX = "reqs_seeded_"
    private const val KEY_LAST_SIGNED_IN_UID = "last_signed_in_uid"
    private const val KEY_FCM_TOKEN = "fcm_token"
    private const val KEY_FCM_SYNCED_TOKEN_PREFIX = "fcm_synced_token_"
    private const val MAX_TRACKED_IDS = 250

    private fun settingsPrefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_SETTINGS, Context.MODE_PRIVATE)

    private fun syncPrefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_SYNC, Context.MODE_PRIVATE)

    fun isSystemNotificationsEnabled(context: Context): Boolean {
        return settingsPrefs(context).getBoolean(KEY_SYSTEM_NOTIFICATIONS_ENABLED, true)
    }

    fun isBackgroundRunningEnabled(context: Context): Boolean {
        return settingsPrefs(context).getBoolean(KEY_BACKGROUND_RUNNING_ENABLED, true)
    }

    @Synchronized
    fun setBackgroundRunningEnabled(context: Context, enabled: Boolean) {
        settingsPrefs(context).edit()
            .putBoolean(KEY_BACKGROUND_RUNNING_ENABLED, enabled)
            .apply()
    }

    fun setAppInForeground(inForeground: Boolean) {
        appInForeground = inForeground
    }

    fun isAppInForeground(): Boolean = appInForeground

    @Synchronized
    fun setLastSignedInUserId(context: Context, userId: String) {
        if (userId.isBlank()) return
        syncPrefs(context).edit()
            .putString(KEY_LAST_SIGNED_IN_UID, userId)
            .apply()
    }

    @Synchronized
    fun getLastSignedInUserId(context: Context): String? {
        return syncPrefs(context).getString(KEY_LAST_SIGNED_IN_UID, null)?.takeIf { it.isNotBlank() }
    }

    @Synchronized
    fun clearLastSignedInUserId(context: Context) {
        syncPrefs(context).edit()
            .remove(KEY_LAST_SIGNED_IN_UID)
            .apply()
    }

    @Synchronized
    fun saveFcmToken(context: Context, token: String) {
        val trimmed = token.trim()
        if (trimmed.isBlank()) return
        syncPrefs(context).edit()
            .putString(KEY_FCM_TOKEN, trimmed)
            .apply()
    }

    @Synchronized
    fun getSavedFcmToken(context: Context): String? {
        return syncPrefs(context).getString(KEY_FCM_TOKEN, null)?.takeIf { it.isNotBlank() }
    }

    @Synchronized
    fun markFcmTokenSynced(context: Context, userId: String, token: String) {
        if (userId.isBlank() || token.isBlank()) return
        syncPrefs(context).edit()
            .putString(KEY_FCM_TOKEN, token)
            .putString("$KEY_FCM_SYNCED_TOKEN_PREFIX$userId", token)
            .apply()
    }

    @Synchronized
    fun isFcmTokenSynced(context: Context, userId: String, token: String): Boolean {
        if (userId.isBlank() || token.isBlank()) return false
        return syncPrefs(context).getString("$KEY_FCM_SYNCED_TOKEN_PREFIX$userId", null) == token
    }

    @Synchronized
    fun isMessagesSeeded(context: Context, userId: String): Boolean {
        if (userId.isBlank()) return false
        return syncPrefs(context).getBoolean("$KEY_MSG_SEEDED_PREFIX$userId", false)
    }

    @Synchronized
    fun markMessagesSeeded(context: Context, userId: String, messageIds: Collection<String>) {
        if (userId.isBlank()) return
        val prefs = syncPrefs(context)
        val existing = loadBoundedSet(prefs.getStringSet("$KEY_MSG_PREFIX$userId", null))
        val merged = clampIds(existing + messageIds.filter { it.isNotBlank() })
        prefs.edit()
            .putStringSet("$KEY_MSG_PREFIX$userId", merged)
            .putBoolean("$KEY_MSG_SEEDED_PREFIX$userId", true)
            .apply()
    }

    @Synchronized
    fun markMessageNotifiedIfNew(context: Context, userId: String, messageId: String): Boolean {
        if (userId.isBlank() || messageId.isBlank()) return false
        val prefs = syncPrefs(context)
        val key = "$KEY_MSG_PREFIX$userId"
        val current = loadBoundedSet(prefs.getStringSet(key, null))
        if (current.contains(messageId)) return false
        val updated = clampIds(current + messageId)
        prefs.edit()
            .putStringSet(key, updated)
            .putBoolean("$KEY_MSG_SEEDED_PREFIX$userId", true)
            .apply()
        return true
    }

    @Synchronized
    fun hasMessageBeenNotified(context: Context, userId: String, messageId: String): Boolean {
        if (userId.isBlank() || messageId.isBlank()) return false
        return loadBoundedSet(syncPrefs(context).getStringSet("$KEY_MSG_PREFIX$userId", null))
            .contains(messageId)
    }

    @Synchronized
    fun isFriendRequestsSeeded(context: Context, userId: String): Boolean {
        if (userId.isBlank()) return false
        return syncPrefs(context).getBoolean("$KEY_REQ_SEEDED_PREFIX$userId", false)
    }

    @Synchronized
    fun markFriendRequestsSeeded(context: Context, userId: String, requestKeys: Collection<String>) {
        if (userId.isBlank()) return
        val prefs = syncPrefs(context)
        val existing = loadBoundedSet(prefs.getStringSet("$KEY_REQ_PREFIX$userId", null))
        val merged = clampIds(existing + requestKeys.filter { it.isNotBlank() })
        prefs.edit()
            .putStringSet("$KEY_REQ_PREFIX$userId", merged)
            .putBoolean("$KEY_REQ_SEEDED_PREFIX$userId", true)
            .apply()
    }

    @Synchronized
    fun markFriendRequestNotifiedIfNew(context: Context, userId: String, requestKey: String): Boolean {
        if (userId.isBlank() || requestKey.isBlank()) return false
        val prefs = syncPrefs(context)
        val key = "$KEY_REQ_PREFIX$userId"
        val current = loadBoundedSet(prefs.getStringSet(key, null))
        if (current.contains(requestKey)) return false
        val updated = clampIds(current + requestKey)
        prefs.edit()
            .putStringSet(key, updated)
            .putBoolean("$KEY_REQ_SEEDED_PREFIX$userId", true)
            .apply()
        return true
    }

    @Synchronized
    fun markCallNotifiedIfNew(context: Context, userId: String, callId: String): Boolean {
        if (userId.isBlank() || callId.isBlank()) return false
        val prefs = syncPrefs(context)
        val key = "$KEY_CALL_PREFIX$userId"
        val current = loadBoundedSet(prefs.getStringSet(key, null))
        if (current.contains(callId)) return false
        val updated = clampIds(current + callId)
        prefs.edit().putStringSet(key, updated).apply()
        return true
    }

    @Synchronized
    fun clearUser(context: Context, userId: String) {
        if (userId.isBlank()) return
        val prefs = syncPrefs(context)
        val editor = prefs.edit()
            .remove("$KEY_MSG_PREFIX$userId")
            .remove("$KEY_REQ_PREFIX$userId")
            .remove("$KEY_CALL_PREFIX$userId")
            .remove("$KEY_MSG_SEEDED_PREFIX$userId")
            .remove("$KEY_REQ_SEEDED_PREFIX$userId")
            .remove("$KEY_FCM_SYNCED_TOKEN_PREFIX$userId")
        if (prefs.getString(KEY_LAST_SIGNED_IN_UID, null) == userId) {
            editor.remove(KEY_LAST_SIGNED_IN_UID)
        }
        editor.apply()
    }

    private fun loadBoundedSet(raw: Set<String>?): LinkedHashSet<String> {
        return LinkedHashSet(raw.orEmpty())
    }

    private fun clampIds(items: Collection<String>): Set<String> {
        val list = items.toList()
        val trimmed = if (list.size > MAX_TRACKED_IDS) {
            list.takeLast(MAX_TRACKED_IDS)
        } else {
            list
        }
        return LinkedHashSet(trimmed)
    }
}
