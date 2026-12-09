package com.example

import android.app.Application
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import com.example.notifications.AppNotificationManager
import com.example.notifications.BackgroundNotificationScheduler
import com.example.notifications.NotificationSyncPrefs
import com.example.notifications.SatBackgroundSyncService
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class SatMessengerApplication : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()
        AppNotificationManager(this).ensureNotificationChannels()
        val authUid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
        if (!authUid.isNullOrBlank()) {
            NotificationSyncPrefs.setLastSignedInUserId(this, authUid)
        }
        val activeUid = authUid ?: NotificationSyncPrefs.getLastSignedInUserId(this)
        if (!activeUid.isNullOrBlank()) {
            if (NotificationSyncPrefs.isSystemNotificationsEnabled(this)) {
                BackgroundNotificationScheduler.schedulePeriodicSync(this)
                val savedToken = NotificationSyncPrefs.getSavedFcmToken(this)
                if (!savedToken.isNullOrBlank() &&
                    !NotificationSyncPrefs.isFcmTokenSynced(this, activeUid, savedToken)
                ) {
                    BackgroundNotificationScheduler.enqueueTokenSync(this, savedToken)
                }
            }
            if (NotificationSyncPrefs.isBackgroundRunningEnabled(this)) {
                SatBackgroundSyncService.startIfAllowed(this)
            }
        }
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    add(ImageDecoderDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .crossfade(true)
            .build()
    }
}
