package com.example.notifications

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

/**
 * Manages Android system notifications posted to the device Notification Center.
 * Handles NotificationChannel registration (Android 8+), runtime POST_NOTIFICATIONS
 * permission checks (Android 13+), deep-link PendingIntents, CallStyle alerts, and cancellation.
 */
class AppNotificationManager(private val context: Context) {

    init {
        ensureNotificationChannels()
    }

    fun ensureNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return

            val messagesChannel = NotificationChannel(
                CHANNEL_MESSAGES_ID,
                context.getString(R.string.notification_channel_messages_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notification_channel_messages_desc)
                enableLights(true)
                enableVibration(true)
                setShowBadge(true)
            }

            val updatesChannel = NotificationChannel(
                CHANNEL_UPDATES_ID,
                context.getString(R.string.notification_channel_updates_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notification_channel_updates_desc)
                setShowBadge(true)
            }

            val callsChannel = NotificationChannel(
                CHANNEL_CALLS_ID,
                context.getString(R.string.notification_channel_calls_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notification_channel_calls_desc)
                enableLights(true)
                enableVibration(true)
                setShowBadge(true)
            }

            val socialChannel = NotificationChannel(
                CHANNEL_SOCIAL_ID,
                context.getString(R.string.notification_channel_social_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notification_channel_social_desc)
                enableLights(true)
                enableVibration(true)
                setShowBadge(true)
            }

            val bgServiceChannel = NotificationChannel(
                CHANNEL_BACKGROUND_SERVICE_ID,
                context.getString(R.string.notification_channel_bg_service_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.notification_channel_bg_service_desc)
                setShowBadge(false)
                enableLights(false)
                enableVibration(false)
            }

            manager.createNotificationChannel(messagesChannel)
            manager.createNotificationChannel(updatesChannel)
            manager.createNotificationChannel(callsChannel)
            manager.createNotificationChannel(socialChannel)
            manager.createNotificationChannel(bgServiceChannel)
        }
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun areNotificationsEnabled(): Boolean {
        return hasNotificationPermission() &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun showMessageNotification(
        chatId: String,
        chatTitle: String,
        senderName: String,
        messageText: String,
        isGroup: Boolean = false
    ): Boolean {
        if (!hasNotificationPermission()) return false
        ensureNotificationChannels()

        val title = if (isGroup && chatTitle.isNotBlank() && chatTitle != senderName) {
            "$senderName • $chatTitle"
        } else {
            senderName.ifBlank { chatTitle.ifBlank { context.getString(R.string.app_name) } }
        }
        val body = messageText.ifBlank { "New message" }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_CHAT_ID, chatId)
        }

        val requestCode = notificationIdForChat(chatId)
        val pendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_MESSAGES_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setContentIntent(pendingIntent)
            .setGroup(GROUP_MESSAGES)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(requestCode, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun showFriendRequestNotification(
        requestId: String,
        fromUserId: String,
        fromUserName: String
    ): Boolean {
        if (!hasNotificationPermission()) return false
        ensureNotificationChannels()

        val safeName = fromUserName.ifBlank {
            fromUserId.takeIf { it.isNotBlank() }?.let { "User_${it.take(6)}" } ?: "SAT Member"
        }
        val title = context.getString(R.string.friend_request_notification_title)
        val body = context.getString(R.string.friend_request_notification_body, safeName)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_NAV_TAB, NAV_TAB_CONTACTS)
        }

        val notifId = notificationIdForFriendRequest(requestId)
        val pendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_SOCIAL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_SOCIAL)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setContentIntent(pendingIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notifId, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun showIncomingCallNotification(
        callId: String,
        callerName: String,
        isVideoCall: Boolean
    ): Boolean {
        if (!hasNotificationPermission()) return false
        ensureNotificationChannels()

        val notifId = notificationIdForCall(callId)
        val safeCaller = callerName.ifBlank { context.getString(R.string.call_incoming_label) }
        val openIntent = PendingIntent.getActivity(
            context,
            notifId,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_CALL_ID, callId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val acceptIntent = PendingIntent.getActivity(
            context,
            notifId + 1,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_CALL_ID, callId)
                putExtra(EXTRA_CALL_ACTION, ACTION_ACCEPT_CALL)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val declineIntent = PendingIntent.getActivity(
            context,
            notifId + 2,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_CALL_ID, callId)
                putExtra(EXTRA_CALL_ACTION, ACTION_DECLINE_CALL)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val person = Person.Builder()
            .setName(safeCaller)
            .setImportant(true)
            .build()

        val callStyle = NotificationCompat.CallStyle.forIncomingCall(person, declineIntent, acceptIntent)
            .setIsVideo(isVideoCall)

        val notification = NotificationCompat.Builder(context, CHANNEL_CALLS_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(safeCaller)
            .setContentText(
                if (isVideoCall) "Incoming SAT Video Call" else "Incoming SAT Voice Call"
            )
            .setStyle(callStyle)
            .addPerson(person)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(openIntent)
            .setFullScreenIntent(openIntent, true)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notifId, notification)
            true
        } catch (_: SecurityException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    fun showOngoingCallNotification(
        callId: String,
        peerName: String,
        isVideoCall: Boolean
    ): Boolean {
        if (!hasNotificationPermission()) return false
        ensureNotificationChannels()

        val notifId = notificationIdForCall(callId)
        val safePeer = peerName.ifBlank { context.getString(R.string.app_name) }
        val openIntent = PendingIntent.getActivity(
            context,
            notifId,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_CALL_ID, callId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val hangUpIntent = PendingIntent.getActivity(
            context,
            notifId + 3,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_CALL_ID, callId)
                putExtra(EXTRA_CALL_ACTION, ACTION_END_CALL)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val person = Person.Builder()
            .setName(safePeer)
            .setImportant(true)
            .build()

        val callStyle = NotificationCompat.CallStyle.forOngoingCall(person, hangUpIntent)
            .setIsVideo(isVideoCall)

        val notification = NotificationCompat.Builder(context, CHANNEL_CALLS_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(safePeer)
            .setContentText(if (isVideoCall) "Ongoing Video Call" else "Ongoing Voice Call")
            .setStyle(callStyle)
            .addPerson(person)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notifId, notification)
            true
        } catch (_: SecurityException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    fun cancelCallNotification(callId: String) {
        NotificationManagerCompat.from(context).cancel(notificationIdForCall(callId))
    }

    fun showBroadcastNotification(
        title: String,
        body: String,
        notificationId: Int = NOTIFICATION_ID_TEST
    ): Boolean {
        if (!hasNotificationPermission()) return false
        ensureNotificationChannels()

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_UPDATES_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun sendTestNotification(): Boolean {
        return showBroadcastNotification(
            title = context.getString(R.string.test_notification_title),
            body = context.getString(R.string.test_notification_body),
            notificationId = NOTIFICATION_ID_TEST
        )
    }

    fun cancelChatNotification(chatId: String) {
        NotificationManagerCompat.from(context).cancel(notificationIdForChat(chatId))
    }

    fun buildBackgroundServiceNotification(pausePendingIntent: PendingIntent? = null): Notification {
        ensureNotificationChannels()

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_BACKGROUND_SYNC,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_BACKGROUND_SERVICE_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.bg_service_notification_title))
            .setContentText(context.getString(R.string.bg_service_notification_body))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openPendingIntent)

        if (pausePendingIntent != null) {
            builder.addAction(
                0,
                context.getString(R.string.bg_service_action_pause),
                pausePendingIntent
            )
        }

        return builder.build()
    }

    fun cancelAll() {
        NotificationManagerCompat.from(context).cancelAll()
    }

    companion object {
        const val CHANNEL_MESSAGES_ID = "sat_messages_channel"
        const val CHANNEL_UPDATES_ID = "sat_updates_channel"
        const val CHANNEL_CALLS_ID = "sat_calls_channel"
        const val CHANNEL_SOCIAL_ID = "sat_friend_requests_channel"
        const val CHANNEL_BACKGROUND_SERVICE_ID = "sat_background_service_channel"
        const val GROUP_MESSAGES = "sat_messenger_messages"
        const val EXTRA_CHAT_ID = "extra_chat_id"
        const val EXTRA_CALL_ID = "extra_call_id"
        const val EXTRA_CALL_ACTION = "extra_call_action"
        const val EXTRA_NAV_TAB = "extra_nav_tab"
        const val NAV_TAB_CONTACTS = "contacts"
        const val ACTION_ACCEPT_CALL = "action_accept_call"
        const val ACTION_DECLINE_CALL = "action_decline_call"
        const val ACTION_END_CALL = "action_end_call"
        const val NOTIFICATION_ID_TEST = 9001
        const val NOTIFICATION_ID_BACKGROUND_SYNC = 9102

        fun notificationIdForChat(chatId: String): Int {
            return (chatId.hashCode() and 0x7FFFFFFF).coerceAtLeast(100)
        }

        fun notificationIdForFriendRequest(requestId: String): Int {
            return 30000 + (requestId.hashCode() and 0x0FFF_FFFF)
        }

        fun notificationIdForCall(callId: String): Int {
            return 50000 + (callId.hashCode() and 0x0FFF_FFFF)
        }
    }
}
