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
import com.nown.app.app.MainActivity
import com.nown.app.app.NownApplication
import com.nown.app.blocking.detector.UsageStatsDetector
import com.nown.app.core.util.NownActions
import com.nown.app.core.util.isNownAccessibilityEnabled
import com.nown.app.core.util.isNownUsageAccessGranted
import com.nown.app.data.SessionRepository
import com.nown.app.data.SettingsRepository
import com.nown.app.device.UnusedAppRestrictionsMonitor
import com.nown.app.domain.model.UnusedAppRestrictionsState
import com.nown.app.device.DeviceProfile
import java.util.concurrent.TimeUnit

/**
 * Active-session process anchor and independent UsageEvents signal source.
 * Accessibility remains the primary fast path; this service is the recovery path.
 */
class SessionForegroundService : Service() {
    private val handler = Handler(Looper.getMainLooper())

    private lateinit var sessionRepository: SessionRepository
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var usageDetector: UsageStatsDetector
    private lateinit var deviceProfile: DeviceProfile
    private lateinit var unusedAppRestrictionsMonitor: UnusedAppRestrictionsMonitor

    private var lastBroadcastPackage: String? = null
    private var lastBroadcastEventTimestamp = 0L
    private var lastNotificationUpdateElapsed = 0L

    private val monitor: Runnable = object : Runnable {
        override fun run() {
            if (!sessionRepository.isActive()) {
                sessionRepository.finishExpired()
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
        settingsRepository = container.settingsRepository
        deviceProfile = container.deviceProfile
        unusedAppRestrictionsMonitor = container.unusedAppRestrictionsMonitor
        unusedAppRestrictionsMonitor.refresh()
        usageDetector = UsageStatsDetector(this)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!sessionRepository.isActive()) {
            sessionRepository.finishExpired()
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
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val remaining = sessionRepository.remainingMillis()
        val minutes = TimeUnit.MILLISECONDS.toMinutes(remaining)
        val seconds = TimeUnit.MILLISECONDS.toSeconds(remaining) % 60
        val remainingText = if (minutes >= 60) {
            val hours = minutes / 60
            val minutePart = minutes % 60
            getString(R.string.notification_remaining_hours_fmt, hours, minutePart)
        } else {
            getString(R.string.notification_remaining_mins_fmt, minutes, seconds)
        }

        val profileLabel = if (deviceProfile.isXiaomiFamily) {
            getString(R.string.notification_profile_hyperos)
        } else {
            getString(R.string.notification_profile_standard)
        }

        val accessibilityEnabled = isNownAccessibilityEnabled(this)
        val usageAccessGranted = isNownUsageAccessGranted(this)
        val nfcAdapter = android.nfc.NfcAdapter.getDefaultAdapter(this)
        val nfcDisabled = nfcAdapter != null && !nfcAdapter.isEnabled
        val powerManager = getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
        val isIgnoringBattery = powerManager?.isIgnoringBatteryOptimizations(packageName) ?: true
        val hyperosRestricted = deviceProfile.isXiaomiFamily &&
            (!isIgnoringBattery || !settingsRepository.hyperOsAutostartConfirmed())

        val unusedAppsNeedAction = unusedAppRestrictionsMonitor.state.value.let {
            it == UnusedAppRestrictionsState.ENABLED || it == UnusedAppRestrictionsState.ERROR
        }
        val hasActionNeeded = unusedAppsNeedAction || !accessibilityEnabled || !usageAccessGranted || hyperosRestricted || nfcDisabled

        val notificationTitle = if (hasActionNeeded) {
            getString(R.string.notification_session_action_needed_title)
        } else {
            getString(R.string.notification_session_title)
        }

        val notificationText = when {
            !accessibilityEnabled || !usageAccessGranted -> getString(R.string.notification_session_action_needed_text)
            nfcDisabled -> getString(R.string.notification_session_nfc_needed_text)
            hyperosRestricted -> getString(R.string.notification_session_hyperos_needed_text)
            unusedAppsNeedAction -> getString(R.string.notification_unused_app_action_needed)
            else -> "$remainingText · $profileLabel"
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
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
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

        fun start(context: Context) {
            val app = context.applicationContext as? NownApplication ?: return
            if (!app.container.sessionRepository.isActive()) return
            runCatching {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, SessionForegroundService::class.java),
                )
            }
        }

        fun stop(context: Context) {
            runCatching { context.stopService(Intent(context, SessionForegroundService::class.java)) }
        }
    }
}
