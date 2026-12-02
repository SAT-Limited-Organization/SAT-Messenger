package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

/**
 * Re-registers notification channels and schedules [BackgroundNotificationScheduler]
 * after device reboot or app update so background notifications keep working even before
 * the user reopens SAT Messenger.
 */
class SatBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            AppNotificationManager(context.applicationContext).ensureNotificationChannels()
            val signedIn = runCatching { Firebase.auth.currentUser != null }.getOrDefault(false)
            if (signedIn && NotificationSyncPrefs.isSystemNotificationsEnabled(context)) {
                BackgroundNotificationScheduler.schedulePeriodicSync(context)
                BackgroundNotificationScheduler.scheduleBackgroundFollowUp(context, delaySeconds = 5L)
            }
        }
    }
}
