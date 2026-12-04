package com.example.notifications

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

/**
 * Schedules and manages persistent background notification listening via Jetpack [WorkManager].
 * Supports:
 * 1. Periodic background Firestore catch-up polling (survives process kill & device reboot).
 * 2. Immediate expedited OneTimeWork handoffs triggered by [SatFirebaseMessagingService] when
 *    FCM push payloads arrive while the app is backgrounded or killed.
 * 3. Delayed connected follow-ups and FCM token synchronization retries.
 *
 * Complies with Google Play Developer Program background execution policies.
 */
object BackgroundNotificationScheduler {

    const val UNIQUE_PERIODIC_WORK_NAME = "sat_bg_notifications_periodic"
    const val UNIQUE_FOLLOW_UP_WORK_NAME = "sat_bg_notifications_followup"
    const val UNIQUE_TOKEN_SYNC_WORK_NAME = "sat_fcm_token_sync"
    const val TAG_NOTIFICATION_WORK = "sat_notification_work"
    const val TAG_FCM_PUSH_WORK = "sat_fcm_push_work"

    private val connectedConstraints: Constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    fun schedulePeriodicSync(context: Context) {
        if (!NotificationSyncPrefs.isSystemNotificationsEnabled(context)) {
            cancelAll(context)
            return
        }
        val request = PeriodicWorkRequestBuilder<BackgroundNotificationWorker>(
            15L,
            TimeUnit.MINUTES
        )
            .setConstraints(connectedConstraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30L, TimeUnit.SECONDS)
            .addTag(TAG_NOTIFICATION_WORK)
            .setInputData(
                workDataOf(
                    BackgroundNotificationWorker.KEY_WORK_MODE to
                        BackgroundNotificationWorker.MODE_SYNC_ALL
                )
            )
            .build()

        runCatching {
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                UNIQUE_PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }

    fun scheduleBackgroundFollowUp(context: Context, delaySeconds: Long = 15L) {
        if (!NotificationSyncPrefs.isSystemNotificationsEnabled(context)) return
        val request = OneTimeWorkRequestBuilder<BackgroundNotificationWorker>()
            .setInitialDelay(delaySeconds.coerceAtLeast(1L), TimeUnit.SECONDS)
            .setConstraints(connectedConstraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15L, TimeUnit.SECONDS)
            .addTag(TAG_NOTIFICATION_WORK)
            .setInputData(
                workDataOf(
                    BackgroundNotificationWorker.KEY_WORK_MODE to
                        BackgroundNotificationWorker.MODE_SYNC_ALL
                )
            )
            .build()

        runCatching {
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                UNIQUE_FOLLOW_UP_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }

    /**
     * Enqueues an expedited [WorkManager] request to deliver an incoming FCM push payload
     * reliably even when the app process was killed, followed by Firestore catch-up sync.
     * Deliberately omits [NetworkType.CONNECTED] so notifications already carried in the FCM
     * payload are posted immediately without waiting for ConnectivityManager callbacks.
     */
    fun enqueueImmediateFcmNotification(
        context: Context,
        payload: Map<String, String>
    ): Boolean {
        if (!NotificationSyncPrefs.isSystemNotificationsEnabled(context)) return false
        val data = buildFcmWorkData(payload)
        val request = OneTimeWorkRequestBuilder<BackgroundNotificationWorker>()
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10L, TimeUnit.SECONDS)
            .addTag(TAG_NOTIFICATION_WORK)
            .addTag(TAG_FCM_PUSH_WORK)
            .setInputData(data)
            .build()

        return runCatching {
            WorkManager.getInstance(context.applicationContext).enqueue(request)
            true
        }.getOrDefault(false)
    }

    /**
     * Persists a refreshed FCM registration token to [NotificationSyncPrefs] and schedules a
     * network-constrained [WorkManager] job to sync it to Firestore even if the app is closed.
     */
    fun enqueueTokenSync(context: Context, token: String): Boolean {
        val trimmed = token.trim()
        if (trimmed.isBlank()) return false
        NotificationSyncPrefs.saveFcmToken(context, trimmed)
        val request = OneTimeWorkRequestBuilder<BackgroundNotificationWorker>()
            .setConstraints(connectedConstraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15L, TimeUnit.SECONDS)
            .addTag(TAG_NOTIFICATION_WORK)
            .setInputData(
                workDataOf(
                    BackgroundNotificationWorker.KEY_WORK_MODE to
                        BackgroundNotificationWorker.MODE_SYNC_TOKEN,
                    BackgroundNotificationWorker.KEY_FCM_TOKEN to trimmed
                )
            )
            .build()

        return runCatching {
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                UNIQUE_TOKEN_SYNC_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
            true
        }.getOrDefault(false)
    }

    fun cancelAll(context: Context) {
        runCatching {
            val wm = WorkManager.getInstance(context.applicationContext)
            wm.cancelUniqueWork(UNIQUE_PERIODIC_WORK_NAME)
            wm.cancelUniqueWork(UNIQUE_FOLLOW_UP_WORK_NAME)
            wm.cancelUniqueWork(UNIQUE_TOKEN_SYNC_WORK_NAME)
            wm.cancelAllWorkByTag(TAG_FCM_PUSH_WORK)
        }
    }

    internal fun buildFcmWorkData(payload: Map<String, String>): Data {
        val builder = Data.Builder()
            .putString(
                BackgroundNotificationWorker.KEY_WORK_MODE,
                BackgroundNotificationWorker.MODE_FCM_MESSAGE
            )

        val mappings = listOf(
            BackgroundNotificationWorker.KEY_FCM_TYPE to listOf("type", "payload_type", "eventType"),
            BackgroundNotificationWorker.KEY_FCM_MESSAGE_ID to listOf("messageId", "msgId", "fcmMessageId"),
            BackgroundNotificationWorker.KEY_FCM_CHAT_ID to listOf("chatId", "roomId", "conversationId"),
            BackgroundNotificationWorker.KEY_FCM_CHAT_TITLE to listOf("chatTitle", "roomName"),
            BackgroundNotificationWorker.KEY_FCM_SENDER_ID to listOf("senderId", "fromUid"),
            BackgroundNotificationWorker.KEY_FCM_SENDER_NAME to listOf("senderName", "authorName"),
            BackgroundNotificationWorker.KEY_FCM_MESSAGE_TEXT to listOf("messageText", "text", "body"),
            BackgroundNotificationWorker.KEY_FCM_IS_GROUP to listOf("isGroup", "group"),
            BackgroundNotificationWorker.KEY_FCM_REQUEST_ID to listOf("requestId", "friendRequestId"),
            BackgroundNotificationWorker.KEY_FCM_FROM_USER_ID to listOf("fromUserId", "requesterId"),
            BackgroundNotificationWorker.KEY_FCM_FROM_USER_NAME to listOf("fromUserName", "requesterName"),
            BackgroundNotificationWorker.KEY_FCM_CALL_ID to listOf("callId", "sessionId"),
            BackgroundNotificationWorker.KEY_FCM_CALLER_NAME to listOf("callerName"),
            BackgroundNotificationWorker.KEY_FCM_IS_VIDEO_CALL to listOf("isVideoCall", "video"),
            BackgroundNotificationWorker.KEY_FCM_TITLE to listOf("title", "notificationTitle"),
            BackgroundNotificationWorker.KEY_FCM_BODY to listOf("body", "notificationBody", "messageText", "text")
        )

        for ((destKey, candidateSourceKeys) in mappings) {
            val value = candidateSourceKeys.firstNotNullOfOrNull { src ->
                payload[src]?.takeIf { it.isNotBlank() }
            }
            if (!value.isNullOrBlank()) {
                builder.putString(destKey, value.take(1000))
            }
        }
        return builder.build()
    }
}
