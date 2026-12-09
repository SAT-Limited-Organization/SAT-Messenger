package com.example.notifications

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Play-Policy-compliant [ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING] foreground service
 * that keeps SAT Messenger connected in the background when the user enables "Run in Background".
 *
 * Uses Firestore real-time snapshot listeners when the UI is backgrounded or closed so direct/group
 * messages, incoming calls, and friend requests notify promptly without relying on aggressive
 * polling or prohibited battery-exemption permissions.
 */
class SatBackgroundSyncService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val registrations = mutableListOf<ListenerRegistration>()
    private var observedUid: String? = null
    private var syncDebounceJob: Job? = null
    private var heartbeatJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if (action == ACTION_STOP) {
            NotificationSyncPrefs.setBackgroundRunningEnabled(applicationContext, false)
            stopServiceGracefully()
            return START_NOT_STICKY
        }

        val appCtx = applicationContext
        if (!NotificationSyncPrefs.isBackgroundRunningEnabled(appCtx)) {
            stopServiceGracefully()
            return START_NOT_STICKY
        }

        val pauseIntent = Intent(appCtx, SatBackgroundSyncService::class.java).apply {
            this.action = ACTION_STOP
        }
        val pausePendingIntent = PendingIntent.getService(
            appCtx,
            REQUEST_CODE_PAUSE,
            pauseIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = AppNotificationManager(appCtx)
            .buildBackgroundServiceNotification(pausePendingIntent)

        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING
        } else {
            0
        }

        val startedForeground = runCatching {
            ServiceCompat.startForeground(
                this,
                AppNotificationManager.NOTIFICATION_ID_BACKGROUND_SYNC,
                notification,
                fgsType
            )
            true
        }.getOrDefault(false)

        if (!startedForeground) {
            stopSelf()
            return START_NOT_STICKY
        }

        _isRunning.value = true

        val authUid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
        if (!authUid.isNullOrBlank()) {
            NotificationSyncPrefs.setLastSignedInUserId(appCtx, authUid)
        }
        val effectiveUid = authUid ?: NotificationSyncPrefs.getLastSignedInUserId(appCtx)

        if (effectiveUid.isNullOrBlank()) {
            stopServiceGracefully()
            return START_NOT_STICKY
        }

        if (NotificationSyncPrefs.isSystemNotificationsEnabled(appCtx)) {
            BackgroundNotificationScheduler.schedulePeriodicSync(appCtx)
        }

        attachRealtimeWatchers(effectiveUid)
        ensureHeartbeatLoop(effectiveUid)

        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        val appCtx = applicationContext
        val uid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
            ?: NotificationSyncPrefs.getLastSignedInUserId(appCtx)
        if (!uid.isNullOrBlank() && NotificationSyncPrefs.isSystemNotificationsEnabled(appCtx)) {
            BackgroundNotificationScheduler.schedulePeriodicSync(appCtx)
            BackgroundNotificationScheduler.scheduleBackgroundFollowUp(appCtx, delaySeconds = 5L)
        }
    }

    override fun onDestroy() {
        syncDebounceJob?.cancel()
        heartbeatJob?.cancel()
        clearRegistrations()
        serviceScope.cancel()
        _isRunning.value = false
        super.onDestroy()
    }

    private fun stopServiceGracefully() {
        syncDebounceJob?.cancel()
        heartbeatJob?.cancel()
        clearRegistrations()
        _isRunning.value = false
        runCatching {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
        stopSelf()
    }

    private fun attachRealtimeWatchers(uid: String) {
        if (observedUid == uid && registrations.isNotEmpty()) return
        clearRegistrations()
        observedUid = uid

        val db = runCatching {
            val dbId = applicationContext.getString(R.string.firestore_database_id)
            FirebaseFirestore.getInstance(dbId)
        }.getOrNull() ?: return

        val triggerSyncIfBackgrounded: () -> Unit = {
            if (!NotificationSyncPrefs.isAppInForeground()) {
                scheduleDebouncedSync(uid)
            }
        }

        runCatching {
            registrations += db.collection("chats")
                .whereArrayContains("memberIds", uid)
                .addSnapshotListener { _, error ->
                    if (error == null) triggerSyncIfBackgrounded()
                }
        }
        runCatching {
            registrations += db.collection("chatRooms")
                .whereArrayContains("memberIds", uid)
                .addSnapshotListener { _, error ->
                    if (error == null) triggerSyncIfBackgrounded()
                }
        }
        runCatching {
            registrations += db.collection("friendRequests")
                .whereArrayContains("participantIds", uid)
                .addSnapshotListener { _, error ->
                    if (error == null) triggerSyncIfBackgrounded()
                }
        }
        runCatching {
            registrations += db.collection("calls")
                .whereArrayContains("participantIds", uid)
                .addSnapshotListener { _, error ->
                    if (error == null) triggerSyncIfBackgrounded()
                }
        }
    }

    private fun scheduleDebouncedSync(uid: String) {
        syncDebounceJob?.cancel()
        syncDebounceJob = serviceScope.launch {
            delay(350L)
            runSyncOnce(uid)
        }
    }

    private fun ensureHeartbeatLoop(uid: String) {
        if (heartbeatJob?.isActive == true) return
        heartbeatJob = serviceScope.launch {
            while (isActive) {
                if (!NotificationSyncPrefs.isBackgroundRunningEnabled(applicationContext)) {
                    stopServiceGracefully()
                    break
                }
                if (!NotificationSyncPrefs.isAppInForeground()) {
                    runSyncOnce(uid)
                }
                delay(HEARTBEAT_INTERVAL_MS)
            }
        }
    }

    private suspend fun runSyncOnce(uid: String) {
        if (!NotificationSyncPrefs.isSystemNotificationsEnabled(applicationContext)) return
        val authUid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull() ?: return
        if (authUid != uid) return
        val db = runCatching {
            val dbId = applicationContext.getString(R.string.firestore_database_id)
            FirebaseFirestore.getInstance(dbId)
        }.getOrNull() ?: return

        try {
            BackgroundNotificationWorker.syncAndNotify(
                context = applicationContext,
                db = db,
                uid = authUid
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Transient offline errors are retried on the next listener event or WorkManager window.
        }
    }

    private fun clearRegistrations() {
        registrations.forEach { reg -> runCatching { reg.remove() } }
        registrations.clear()
        observedUid = null
    }

    companion object {
        const val ACTION_START = "com.example.notifications.ACTION_START_BG_SYNC"
        const val ACTION_STOP = "com.example.notifications.ACTION_STOP_BG_SYNC"
        private const val REQUEST_CODE_PAUSE = 9103
        private const val HEARTBEAT_INTERVAL_MS = 60_000L

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun startIfAllowed(context: Context): Boolean {
            val appCtx = context.applicationContext
            if (!NotificationSyncPrefs.isBackgroundRunningEnabled(appCtx)) {
                return false
            }
            val uid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
                ?: NotificationSyncPrefs.getLastSignedInUserId(appCtx)
            if (uid.isNullOrBlank()) {
                return false
            }

            val intent = Intent(appCtx, SatBackgroundSyncService::class.java).apply {
                action = ACTION_START
            }
            return runCatching {
                ContextCompat.startForegroundService(appCtx, intent)
                true
            }.getOrDefault(false)
        }

        fun stop(context: Context) {
            val appCtx = context.applicationContext
            _isRunning.value = false
            runCatching {
                appCtx.stopService(Intent(appCtx, SatBackgroundSyncService::class.java))
            }
        }
    }
}
