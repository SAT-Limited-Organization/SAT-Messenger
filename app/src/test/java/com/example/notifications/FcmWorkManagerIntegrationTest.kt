package com.example.notifications

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.impl.utils.SynchronousExecutor
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FcmWorkManagerIntegrationTest {

    private lateinit var context: Application
    private lateinit var notificationManager: NotificationManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        val config = Configuration.Builder()
            .setMinimumLoggingLevel(Log.DEBUG)
            .setExecutor(SynchronousExecutor())
            .build()
        runCatching { WorkManagerTestInitHelper.initializeTestWorkManager(context, config) }
            .recoverCatching { WorkManager.initialize(context, config) }

        notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.cancelAll()
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        context.getSharedPreferences("sat_notification_prefs", Context.MODE_PRIVATE).edit().clear().apply()
        context.getSharedPreferences("sat_bg_notifications_sync", Context.MODE_PRIVATE).edit().clear().apply()
        BackgroundNotificationScheduler.cancelAll(context)
    }

    @Test
    fun manifestRegistersSatFirebaseMessagingService() {
        val intent = Intent("com.google.firebase.MESSAGING_EVENT").setPackage(context.packageName)
        val services = context.packageManager.queryIntentServices(intent, 0)
        assertTrue(
            "Expected SatFirebaseMessagingService to handle MESSAGING_EVENT",
            services.any { it.serviceInfo.name == SatFirebaseMessagingService::class.java.name }
        )
    }

    @Test
    fun fcmPushPayload_enqueuesWorkManagerWorkAndSchedulesPeriodicSync() {
        val uid = "user_killed_1"
        NotificationSyncPrefs.setLastSignedInUserId(context, uid)

        val remoteMessage = RemoteMessage.Builder("815554441605@fcm.googleapis.com")
            .setMessageId("fcm_msg_100")
            .addData("type", "message")
            .addData("chatId", "chat_alpha")
            .addData("chatTitle", "Alice")
            .addData("senderId", "alice_uid")
            .addData("senderName", "Alice")
            .addData("messageId", "msg_100")
            .addData("messageText", "Urgent update while killed")
            .build()

        val payload = SatFirebaseMessagingService.extractPayloadMap(remoteMessage)
        val enqueued = SatFirebaseMessagingService.handleIncomingPushPayload(context, payload)

        assertTrue(enqueued)
        val wm = WorkManager.getInstance(context)
        val pushWork = wm.getWorkInfosByTag(BackgroundNotificationScheduler.TAG_FCM_PUSH_WORK).get()
        assertTrue(
            "Expected at least one WorkManager request tagged for FCM push processing",
            pushWork.isNotEmpty()
        )
        val periodicWork = wm.getWorkInfosForUniqueWork(
            BackgroundNotificationScheduler.UNIQUE_PERIODIC_WORK_NAME
        ).get()
        assertTrue(
            "Expected periodic WorkManager sync to stay scheduled after FCM wake",
            periodicWork.any {
                it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.RUNNING
            }
        )
    }

    @Test
    fun fcmTokenRefresh_savesTokenAndEnqueuesTokenSyncWorker() {
        val token = "fcm_token_abc_123"
        val enqueued = SatFirebaseMessagingService.handleTokenRefresh(context, token)

        assertTrue(enqueued)
        assertEquals(token, NotificationSyncPrefs.getSavedFcmToken(context))

        val wm = WorkManager.getInstance(context)
        val tokenWork = wm.getWorkInfosForUniqueWork(
            BackgroundNotificationScheduler.UNIQUE_TOKEN_SYNC_WORK_NAME
        ).get()
        assertTrue(tokenWork.isNotEmpty())
    }

    @Test
    fun processFcmPayload_postsMessageRequestAndCallWithoutDuplicates() {
        runBlocking {
            val uid = "bob_offline_uid"

            val messageData = BackgroundNotificationScheduler.buildFcmWorkData(
                mapOf(
                    "type" to "message",
                    "chatId" to "chat_99",
                    "chatTitle" to "SAT Ops",
                    "senderId" to "alice_uid",
                    "senderName" to "Alice",
                    "messageId" to "msg_99",
                    "messageText" to "Check the telemetry feed.",
                    "isGroup" to "true"
                )
            )
            assertTrue(BackgroundNotificationWorker.processFcmPayload(context, null, uid, messageData))
            assertFalse(BackgroundNotificationWorker.processFcmPayload(context, null, uid, messageData))

            // Self-sent push must not notify the sender
            val selfMessageData = BackgroundNotificationScheduler.buildFcmWorkData(
                mapOf(
                    "type" to "message",
                    "chatId" to "chat_99",
                    "senderId" to uid,
                    "senderName" to "Bob",
                    "messageId" to "msg_self",
                    "messageText" to "My own message"
                )
            )
            assertFalse(BackgroundNotificationWorker.processFcmPayload(context, null, uid, selfMessageData))

            val friendReqData = BackgroundNotificationScheduler.buildFcmWorkData(
                mapOf(
                    "type" to "friend_request",
                    "requestId" to "alice_bob",
                    "fromUserId" to "alice_uid",
                    "fromUserName" to "Alice"
                )
            )
            assertTrue(BackgroundNotificationWorker.processFcmPayload(context, null, uid, friendReqData))
            assertFalse(BackgroundNotificationWorker.processFcmPayload(context, null, uid, friendReqData))

            val callData = BackgroundNotificationScheduler.buildFcmWorkData(
                mapOf(
                    "type" to "call",
                    "callId" to "call_42",
                    "senderId" to "alice_uid",
                    "callerName" to "Alice",
                    "isVideoCall" to "true"
                )
            )
            assertTrue(BackgroundNotificationWorker.processFcmPayload(context, null, uid, callData))
            assertFalse(BackgroundNotificationWorker.processFcmPayload(context, null, uid, callData))

            val posted = shadowOf(notificationManager).allNotifications
            assertEquals(3, posted.size)
            assertTrue(
                posted.any {
                    it.extras.getString(Notification.EXTRA_TITLE) == "Alice • SAT Ops" &&
                        it.extras.getString(Notification.EXTRA_TEXT) == "Check the telemetry feed."
                }
            )
            assertTrue(
                posted.any { it.extras.getString(Notification.EXTRA_TITLE) == "New Friend Request" }
            )
            assertTrue(
                posted.any { it.extras.getString(Notification.EXTRA_TITLE) == "Alice" }
            )
        }
    }

    @Test
    fun backgroundNotificationWorker_fcmMode_postsNotificationWhenProcessWokenKilled() {
        runBlocking {
            val uid = "killed_proc_uid"
            NotificationSyncPrefs.setLastSignedInUserId(context, uid)

            val inputData = BackgroundNotificationScheduler.buildFcmWorkData(
                mapOf(
                    "type" to "message",
                    "chatId" to "chat_wake",
                    "chatTitle" to "Alice",
                    "senderId" to "alice_uid",
                    "senderName" to "Alice",
                    "messageId" to "msg_wake_1",
                    "messageText" to "Delivered after process kill"
                )
            )
            val worker = TestListenableWorkerBuilder<BackgroundNotificationWorker>(
                context = context,
                inputData = inputData
            ).build()

            val result = worker.doWork()
            assertEquals(ListenableWorker.Result.success(), result)

            val notifications = shadowOf(notificationManager).allNotifications
            assertEquals(1, notifications.size)
            assertEquals(
                "Delivered after process kill",
                notifications.first().extras.getString(Notification.EXTRA_TEXT)
            )
        }
    }

    @Test
    fun bootReceiver_reschedulesWorkManagerWhenCachedUserExists() {
        val uid = "boot_user_1"
        NotificationSyncPrefs.setLastSignedInUserId(context, uid)

        SatBootReceiver().onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))

        val wm = WorkManager.getInstance(context)
        val periodicInfos = wm.getWorkInfosForUniqueWork(
            BackgroundNotificationScheduler.UNIQUE_PERIODIC_WORK_NAME
        ).get()
        val followUpInfos = wm.getWorkInfosForUniqueWork(
            BackgroundNotificationScheduler.UNIQUE_FOLLOW_UP_WORK_NAME
        ).get()

        assertTrue(periodicInfos.isNotEmpty())
        assertTrue(followUpInfos.isNotEmpty())
    }
}
