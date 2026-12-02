package com.example

import android.app.Application
import com.example.notifications.AppNotificationManager
import com.example.notifications.BackgroundNotificationScheduler
import com.example.notifications.NotificationSyncPrefs
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class SatMessengerApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppNotificationManager(this).ensureNotificationChannels()
        val signedIn = runCatching { Firebase.auth.currentUser != null }.getOrDefault(false)
        if (signedIn && NotificationSyncPrefs.isSystemNotificationsEnabled(this)) {
            BackgroundNotificationScheduler.schedulePeriodicSync(this)
        }
    }
}
