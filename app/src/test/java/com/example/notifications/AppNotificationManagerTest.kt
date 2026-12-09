package com.example.notifications

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.util.Log
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.impl.utils.SynchronousExecutor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppNotificationManagerTest {

    private lateinit var context: Application
    private lateinit var notificationManager: NotificationManager
    private lateinit var appNotificationManager: AppNotificationManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        appNotificationManager = AppNotificationManager(context)
    }

    @Test
    fun createsNotificationChannelsOnInitialization() {
        val messagesChannel = notificationManager.getNotificationChannel(AppNotificationManager.CHANNEL_MESSAGES_ID)
        val updatesChannel = notificationManager.getNotificationChannel(AppNotificationManager.CHANNEL_UPDATES_ID)

        assertNotNull(messagesChannel)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, messagesChannel?.importance)
        assertNotNull(updatesChannel)
        assertEquals(NotificationManager.IMPORTANCE_DEFAULT, updatesChannel?.importance)
    }

    @Test
    fun showMessageNotification_whenPermissionDenied_returnsFalseAndPostsNothing() {
        shadowOf(context).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)

        val posted = appNotificationManager.showMessageNotification(
            chatId = "chat_denied",
            chatTitle = "Alice",
            senderName = "Alice",
            messageText = "Hello!"
        )

        assertFalse(posted)
        assertEquals(0, shadowOf(notificationManager).allNotifications.size)
    }

    @Test
    fun showMessageNotification_whenPermissionGranted_postsToNotificationCenter() {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        val posted = appNotificationManager.showMessageNotification(
            chatId = "chat_123",
            chatTitle = "Engineering Room",
            senderName = "Simbarashe",
            messageText = "Deployment is live.",
            isGroup = true
        )

        assertTrue(posted)
        val notifications = shadowOf(notificationManager).allNotifications
        assertEquals(1, notifications.size)
        val postedNotification = notifications.first()
        assertEquals("Simbarashe • Engineering Room", postedNotification.extras.getString(Notification.EXTRA_TITLE))
        assertEquals("Deployment is live.", postedNotification.extras.getString(Notification.EXTRA_TEXT))

        appNotificationManager.cancelChatNotification("chat_123")
        assertEquals(0, shadowOf(notificationManager).allNotifications.size)
    }

    @Test
    fun sendTestNotification_whenPermissionGranted_postsBroadcastNotification() {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        val posted = appNotificationManager.sendTestNotification()

        assertTrue(posted)
        val notifications = shadowOf(notificationManager).allNotifications
        assertEquals(1, notifications.size)
    }

    @Test
    fun showFriendRequestNotification_whenPermissionGranted_postsWithContactsDeepLink() {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        val posted = appNotificationManager.showFriendRequestNotification(
            requestId = "alice_bob",
            fromUserId = "alice_123",
            fromUserName = "Alice Executive"
        )

        assertTrue(posted)
        val socialChannel = notificationManager.getNotificationChannel(AppNotificationManager.CHANNEL_SOCIAL_ID)
        assertNotNull(socialChannel)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, socialChannel?.importance)

        val notifications = shadowOf(notificationManager).allNotifications
        assertEquals(1, notifications.size)
        val postedNotification = notifications.first()
        assertEquals("New Friend Request", postedNotification.extras.getString(Notification.EXTRA_TITLE))
        assertTrue(
            postedNotification.extras.getString(Notification.EXTRA_TEXT)
                ?.contains("Alice Executive") == true
        )
        val pendingShadow = shadowOf(postedNotification.contentIntent)
        val launchIntent: Intent = pendingShadow.savedIntent
        assertEquals(
            AppNotificationManager.NAV_TAB_CONTACTS,
            launchIntent.getStringExtra(AppNotificationManager.EXTRA_NAV_TAB)
        )
    }

    @Test
    fun notificationSyncPrefs_deduplicatesMessagesRequestsAndCallsAcrossWorkers() {
        val uid = "sync_user_1"
        NotificationSyncPrefs.clearUser(context, uid)

        assertTrue(NotificationSyncPrefs.markMessageNotifiedIfNew(context, uid, "msg_1"))
        assertFalse(NotificationSyncPrefs.markMessageNotifiedIfNew(context, uid, "msg_1"))

        assertTrue(NotificationSyncPrefs.markFriendRequestNotifiedIfNew(context, uid, "req_1:100"))
        assertFalse(NotificationSyncPrefs.markFriendRequestNotifiedIfNew(context, uid, "req_1:100"))
        // Re-request with newer timestamp notifies again
        assertTrue(NotificationSyncPrefs.markFriendRequestNotifiedIfNew(context, uid, "req_1:200"))

        assertTrue(NotificationSyncPrefs.markCallNotifiedIfNew(context, uid, "call_1"))
        assertFalse(NotificationSyncPrefs.markCallNotifiedIfNew(context, uid, "call_1"))

        NotificationSyncPrefs.clearUser(context, uid)
        assertTrue(NotificationSyncPrefs.markMessageNotifiedIfNew(context, uid, "msg_1"))
    }

    @Test
    fun backgroundNotificationScheduler_enqueuesPeriodicAndFollowUpWork() {
        val config = Configuration.Builder()
            .setMinimumLoggingLevel(Log.DEBUG)
            .setExecutor(SynchronousExecutor())
            .build()
        runCatching { WorkManager.initialize(context, config) }

        BackgroundNotificationScheduler.schedulePeriodicSync(context)
        BackgroundNotificationScheduler.scheduleBackgroundFollowUp(context, delaySeconds = 15L)

        val wm = WorkManager.getInstance(context)
        val periodicInfos = wm.getWorkInfosForUniqueWork(
            BackgroundNotificationScheduler.UNIQUE_PERIODIC_WORK_NAME
        ).get()
        val followUpInfos = wm.getWorkInfosForUniqueWork(
            BackgroundNotificationScheduler.UNIQUE_FOLLOW_UP_WORK_NAME
        ).get()

        assertTrue(periodicInfos.any { it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.RUNNING })
        assertTrue(followUpInfos.any { it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.RUNNING })

        BackgroundNotificationScheduler.cancelAll(context)
        val cancelledPeriodic = wm.getWorkInfosForUniqueWork(
            BackgroundNotificationScheduler.UNIQUE_PERIODIC_WORK_NAME
        ).get()
        assertTrue(cancelledPeriodic.all { it.state == WorkInfo.State.CANCELLED })
    }

    @Test
    fun manifestDeclaresReceiveBootCompletedAndPlayCompliantForegroundService() {
        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS or PackageManager.GET_SERVICES
        )
        val permissions = pkgInfo.requestedPermissions?.toList().orEmpty()
        assertTrue(permissions.contains(Manifest.permission.RECEIVE_BOOT_COMPLETED))
        assertTrue(permissions.contains(Manifest.permission.FOREGROUND_SERVICE))
        assertTrue(permissions.contains(Manifest.permission.FOREGROUND_SERVICE_REMOTE_MESSAGING))
        assertFalse(permissions.contains(Manifest.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS))

        val bgServiceInfo = pkgInfo.services?.firstOrNull {
            it.name == SatBackgroundSyncService::class.java.name
        }
        assertNotNull(bgServiceInfo)
        assertFalse(bgServiceInfo!!.exported)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            assertEquals(
                ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING,
                bgServiceInfo.foregroundServiceType
            )
        }
    }

    @Test
    fun backgroundServiceNotificationChannelAndTogglePersistCleanly() {
        val bgChannel = notificationManager.getNotificationChannel(
            AppNotificationManager.CHANNEL_BACKGROUND_SERVICE_ID
        )
        assertNotNull(bgChannel)
        assertEquals(NotificationManager.IMPORTANCE_LOW, bgChannel?.importance)

        val bgNotification = appNotificationManager.buildBackgroundServiceNotification()
        assertEquals(
            "SAT Messenger Background Sync Active",
            bgNotification.extras.getString(Notification.EXTRA_TITLE)
        )

        assertTrue(NotificationSyncPrefs.isBackgroundRunningEnabled(context))
        NotificationSyncPrefs.setBackgroundRunningEnabled(context, false)
        assertFalse(NotificationSyncPrefs.isBackgroundRunningEnabled(context))
        NotificationSyncPrefs.setBackgroundRunningEnabled(context, true)
        assertTrue(NotificationSyncPrefs.isBackgroundRunningEnabled(context))
    }
}
