package com.example.notifications

import android.content.Context
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * Firebase Cloud Messaging service that handles incoming push messages and token refreshes
 * even when SAT Messenger is backgrounded or process-killed. Every incoming push is handed off
 * immediately to Jetpack [androidx.work.WorkManager] via expedited work in
 * [BackgroundNotificationScheduler] so notifications and Firestore catch-up run reliably within
 * Android's background execution limits.
 */
class SatFirebaseMessagingService : FirebaseMessagingService() {

    @Deprecated("Superclass method is deprecated")
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        handleTokenRefresh(applicationContext, token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val payload = extractPayloadMap(message)
        handleIncomingPushPayload(applicationContext, payload)
    }

    internal companion object {

        fun extractPayloadMap(message: RemoteMessage): Map<String, String> {
            val merged = linkedMapOf<String, String>()
            merged.putAll(message.data)
            message.notification?.let { notif ->
                notif.title?.takeIf { it.isNotBlank() }?.let { merged.putIfAbsent("title", it) }
                notif.body?.takeIf { it.isNotBlank() }?.let { merged.putIfAbsent("body", it) }
            }
            message.messageId?.takeIf { it.isNotBlank() }?.let {
                merged.putIfAbsent("fcmMessageId", it)
            }
            if (message.sentTime > 0L) {
                merged.putIfAbsent("sentTime", message.sentTime.toString())
            }
            return merged
        }

        fun handleTokenRefresh(context: Context, token: String): Boolean {
            val trimmed = token.trim()
            if (trimmed.isBlank()) return false
            NotificationSyncPrefs.saveFcmToken(context, trimmed)
            return BackgroundNotificationScheduler.enqueueTokenSync(context, trimmed)
        }

        fun handleIncomingPushPayload(context: Context, payload: Map<String, String>): Boolean {
            val appCtx = context.applicationContext
            AppNotificationManager(appCtx).ensureNotificationChannels()
            if (!NotificationSyncPrefs.isSystemNotificationsEnabled(appCtx)) {
                return false
            }

            val hasSession = runCatching { Firebase.auth.currentUser != null }.getOrDefault(false) ||
                !NotificationSyncPrefs.getLastSignedInUserId(appCtx).isNullOrBlank()
            if (hasSession) {
                BackgroundNotificationScheduler.schedulePeriodicSync(appCtx)
            }

            return BackgroundNotificationScheduler.enqueueImmediateFcmNotification(appCtx, payload)
        }
    }
}
