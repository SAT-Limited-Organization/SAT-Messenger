package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

/**
 * Re-registers notification channels and schedules [BackgroundNotificationScheduler]
 * after device reboot or app update so background FCM + WorkManager listening keeps working
 * even before the user reopens SAT Messenger.
 */
class SatBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            val appCtx = context.applicationContext
            AppNotificationManager(appCtx).ensureNotificationChannels()
            val authUid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
            if (!authUid.isNullOrBlank()) {
                NotificationSyncPrefs.setLastSignedInUserId(appCtx, authUid)
            }
            val activeUid = authUid ?: NotificationSyncPrefs.getLastSignedInUserId(appCtx)
            if (!activeUid.isNullOrBlank()) {
                if (NotificationSyncPrefs.isSystemNotificationsEnabled(appCtx)) {
                    BackgroundNotificationScheduler.schedulePeriodicSync(appCtx)
                    BackgroundNotificationScheduler.scheduleBackgroundFollowUp(appCtx, delaySeconds = 5L)
                    val savedToken = NotificationSyncPrefs.getSavedFcmToken(appCtx)
                    if (!savedToken.isNullOrBlank() &&
                        !NotificationSyncPrefs.isFcmTokenSynced(appCtx, activeUid, savedToken)
                    ) {
                        BackgroundNotificationScheduler.enqueueTokenSync(appCtx, savedToken)
                    }
                }
                if (NotificationSyncPrefs.isBackgroundRunningEnabled(appCtx)) {
                    SatBackgroundSyncService.startIfAllowed(appCtx)
                }
            }
        }
    }
}
