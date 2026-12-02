package com.example.notifications

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

/**
 * Schedules and manages background notification sync via Jetpack [WorkManager].
 * Complies with Google Play Developer Program background execution policies.
 */
object BackgroundNotificationScheduler {

    const val UNIQUE_PERIODIC_WORK_NAME = "sat_bg_notifications_periodic"
    const val UNIQUE_FOLLOW_UP_WORK_NAME = "sat_bg_notifications_followup"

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
            .build()

        runCatching {
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                UNIQUE_FOLLOW_UP_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }

    fun cancelAll(context: Context) {
        runCatching {
            val wm = WorkManager.getInstance(context.applicationContext)
            wm.cancelUniqueWork(UNIQUE_PERIODIC_WORK_NAME)
            wm.cancelUniqueWork(UNIQUE_FOLLOW_UP_WORK_NAME)
        }
    }
}
