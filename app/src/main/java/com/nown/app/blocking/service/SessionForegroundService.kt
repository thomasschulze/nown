package com.nown.app.blocking.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.nown.app.R
import com.nown.app.app.NownApplication
import com.nown.app.blocking.detector.UsageStatsDetector
import com.nown.app.core.util.NownActions
import com.nown.app.core.util.mainScreenIntent
import com.nown.app.data.SessionRepository
import com.nown.app.device.DeviceProfile
import com.nown.app.device.ProtectionStatusReader
import com.nown.app.diagnostics.DeviceDiagnostics
import com.nown.app.session.SessionNotificationContent
import com.nown.app.session.SessionRuntimeCoordinator
import com.nown.app.session.SessionServiceController

/**
 * Active-session process anchor and independent UsageEvents signal source.
 * Accessibility remains the primary fast path; this service is the recovery path.
 */
class SessionForegroundService : Service() {
    private val handler = Handler(Looper.getMainLooper())

    private lateinit var sessionRepository: SessionRepository
    private lateinit var sessionRuntimeCoordinator: SessionRuntimeCoordinator
    private lateinit var protectionStatusReader: ProtectionStatusReader
    private lateinit var usageDetector: UsageStatsDetector
    private lateinit var deviceProfile: DeviceProfile

    private var lastBroadcastPackage: String? = null
    private var lastBroadcastEventTimestamp = 0L
    private var lastNotificationUpdateElapsed = 0L

    private val monitor: Runnable = object : Runnable {
        override fun run() {
            if (!sessionRepository.isActive()) {
                sessionRuntimeCoordinator.finishExpired()
                stopSelfSafely()
                return
            }

            usageDetector.latestForeground(USAGE_LOOKBACK_MS)?.let { detected ->
                if (detected.packageName != packageName &&
                    (detected.packageName != lastBroadcastPackage || detected.timestamp > lastBroadcastEventTimestamp)
                ) {
                    lastBroadcastPackage = detected.packageName
                    lastBroadcastEventTimestamp = detected.timestamp
                    sendBroadcast(
                        Intent(NownActions.ACTION_FOREGROUND_PACKAGE)
                            .setPackage(packageName)
                            .putExtra(NownActions.EXTRA_PACKAGE_NAME, detected.packageName),
                    )
                }
            }

            val nowElapsed = SystemClock.elapsedRealtime()
            if (nowElapsed - lastNotificationUpdateElapsed >= NOTIFICATION_UPDATE_MS) {
                updateNotification()
                lastNotificationUpdateElapsed = nowElapsed
            }
            handler.postDelayed(monitor, deviceProfile.reliabilityProfile.usagePollIntervalMs)
        }
    }

    override fun onCreate() {
        super.onCreate()
        val container = (application as NownApplication).container
        sessionRepository = container.sessionRepository
        sessionRuntimeCoordinator = container.sessionRuntimeCoordinator
        protectionStatusReader = container.protectionStatusReader
        deviceProfile = container.deviceProfile
        usageDetector = UsageStatsDetector(this)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        DeviceDiagnostics.event("session_service.start_command", "live_check_active=${sessionRepository.isActive()}")
        if (!sessionRepository.isActive()) {
            sessionRuntimeCoordinator.finishExpired()
            stopSelfSafely()
            return START_NOT_STICKY
        }

        startAsForeground()
        lastNotificationUpdateElapsed = SystemClock.elapsedRealtime()
        handler.removeCallbacks(monitor)
        handler.post(monitor)
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startAsForeground() {
        val foregroundType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(), foregroundType)
    }

    private fun updateNotification() {
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager)
            .notify(NOTIFICATION_ID, buildNotification())
    }

    private fun buildNotification(): android.app.Notification {
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            mainScreenIntent()
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val content = SessionNotificationContent.of(
            remainingMillis = sessionRepository.remainingMillis(),
            warning = protectionStatusReader.read().sessionWarning,
            hyperOsProfile = deviceProfile.isXiaomiFamily,
        )
        val notificationTitle = when (content) {
            is SessionNotificationContent.Running -> getString(R.string.notification_session_title)
            is SessionNotificationContent.ActionNeeded -> getString(R.string.notification_session_action_needed_title)
        }
        val notificationText = when (content) {
            is SessionNotificationContent.Running -> getString(
                R.string.notification_running_fmt,
                remainingText(content.remaining),
                getString(
                    if (content.hyperOsProfile) {
                        R.string.notification_profile_hyperos
                    } else {
                        R.string.notification_profile_standard
                    },
                ),
            )

            is SessionNotificationContent.ActionNeeded -> when (content.reason) {
                SessionNotificationContent.Reason.DETECTION -> getString(
                    R.string.notification_session_action_needed_text,
                )

                SessionNotificationContent.Reason.NFC -> getString(R.string.notification_session_nfc_needed_text)

                SessionNotificationContent.Reason.HYPEROS -> getString(
                    R.string.notification_session_hyperos_needed_text,
                )
            }
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_lock)
            .setContentTitle(notificationTitle)
            .setContentText(notificationText)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            // Android 12+ may hold back a foreground-service notification for up to
            // 10 s. Show it at once so a started session is confirmed right away and
            // "Action needed" warnings are not delayed.
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    private fun remainingText(remaining: SessionNotificationContent.RemainingTime): String = when (remaining) {
        is SessionNotificationContent.RemainingTime.Hours ->
            getString(R.string.notification_remaining_hours_fmt, remaining.hours, remaining.minutes)

        is SessionNotificationContent.RemainingTime.Minutes ->
            getString(R.string.notification_remaining_mins_fmt, remaining.minutes, remaining.seconds)
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.notification_channel_description)
            setShowBadge(false)
        }
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager)
            .createNotificationChannel(channel)
    }

    private fun stopSelfSafely() {
        handler.removeCallbacksAndMessages(null)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    companion object {
        private const val CHANNEL_ID = "nown_active_session"
        private const val NOTIFICATION_ID = 1107
        private const val USAGE_LOOKBACK_MS = 12_000L
        private const val NOTIFICATION_UPDATE_MS = 1_000L

        /** Starts and stops this service for the session layer. */
        fun controller(context: Context, isSessionActive: () -> Boolean): SessionServiceController =
            object : SessionServiceController {
                private val appContext = context.applicationContext

                override fun start() {
                    // A foreground service must call startForeground promptly; never
                    // start it without a session it could show.
                    if (!isSessionActive()) return
                    runCatching {
                        ContextCompat.startForegroundService(
                            appContext,
                            Intent(appContext, SessionForegroundService::class.java),
                        )
                    }.onFailure { error ->
                        // Starting can be refused (e.g. background start limits); make it
                        // visible in debug diagnostics instead of failing silently.
                        DeviceDiagnostics.event(
                            "session_service.start_failed",
                            "${error.javaClass.simpleName}: ${error.message}",
                        )
                    }
                }

                override fun stop() {
                    runCatching { appContext.stopService(Intent(appContext, SessionForegroundService::class.java)) }
                }
            }
    }
}
