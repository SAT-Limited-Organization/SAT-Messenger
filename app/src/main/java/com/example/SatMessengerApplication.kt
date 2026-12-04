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
        val authUid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
        if (!authUid.isNullOrBlank()) {
            NotificationSyncPrefs.setLastSignedInUserId(this, authUid)
        }
        val activeUid = authUid ?: NotificationSyncPrefs.getLastSignedInUserId(this)
        if (!activeUid.isNullOrBlank() && NotificationSyncPrefs.isSystemNotificationsEnabled(this)) {
            BackgroundNotificationScheduler.schedulePeriodicSync(this)
            val savedToken = NotificationSyncPrefs.getSavedFcmToken(this)
            if (!savedToken.isNullOrBlank() &&
                !NotificationSyncPrefs.isFcmTokenSynced(this, activeUid, savedToken)
            ) {
                BackgroundNotificationScheduler.enqueueTokenSync(this, savedToken)
            }
        }
    }
}
