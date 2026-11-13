package com.nown.app.blocking.service

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import androidx.core.content.ContextCompat
import com.nown.app.app.NownApplication
import com.nown.app.app.SessionRuntimeCoordinator
import com.nown.app.blocking.detector.AccessibilityDetector
import com.nown.app.blocking.detector.UsageStatsDetector
import com.nown.app.blocking.overlay.BlockOverlayController
import com.nown.app.core.util.NownActions
import com.nown.app.data.SessionRepository
import com.nown.app.data.SettingsRepository
import com.nown.app.device.DeviceProfile
import com.nown.app.diagnostics.DeviceDiagnostics
import com.nown.app.domain.usecase.ShouldBlockApp

/**
 * Thin Android entry point for Nown's blocking engine.
 *
 * Foreground detection, blocking rules, session state and overlay rendering live in separate
 * components. This service coordinates those components and owns only Accessibility lifecycle.
 */
class NownAccessibilityService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())

    private lateinit var sessionRepository: SessionRepository
    private lateinit var sessionRuntimeCoordinator: SessionRuntimeCoordinator
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var shouldBlockApp: ShouldBlockApp
    private lateinit var deviceProfile: DeviceProfile
    private lateinit var accessibilityDetector: AccessibilityDetector
    private lateinit var usageDetector: UsageStatsDetector
    private lateinit var overlayController: BlockOverlayController

    private var lastForegroundPackage: String? = null
    private var lastForegroundSignalElapsed = 0L
    private var receiverRegistered = false
    private var suppressBlockingUntilElapsed = 0L
    private var pendingOverlayExitPackage: String? = null

    // True while Nown's own UI fills the screen. The block overlay is an accessibility
    // overlay above every app, including Nown, so it must step aside while Nown is
    // in front, e.g. after a puck tap on a blocked app opens the end-session dialog.
    private var nownUiVisible = false

    private val confirmOverlayExit = Runnable {
        val expectedPackage = pendingOverlayExitPackage
        pendingOverlayExitPackage = null

        if (!sessionRepository.isActive() || !::overlayController.isInitialized || !overlayController.isShowing) {
            return@Runnable
        }

        // While the Nown overlay is visible, Accessibility can still inspect the app window
        // beneath it. Prefer that over transient launcher/system events before dismissing.
        val confirmedPackage = accessibilityDetector.activeWindowPackage(
            excludedPackage = packageName,
            transientPackages = TRANSIENT_SYSTEM_PACKAGES,
        ) ?: usageDetector.latestForeground(EXIT_CONFIRM_LOOKBACK_MS)
            ?.packageName
            ?.takeIf { it != packageName }
            ?: expectedPackage

        if (confirmedPackage.isNullOrBlank() || confirmedPackage in TRANSIENT_SYSTEM_PACKAGES) {
            return@Runnable
        }

        if (shouldBlockApp(confirmedPackage)) {
            rememberForegroundSignal(confirmedPackage)
            overlayController.show(confirmedPackage)
            return@Runnable
        }

        rememberForegroundSignal(confirmedPackage)
        overlayController.hide()
    }

    private val homePackages: Set<String> by lazy { resolveHomePackages() }

    private val sessionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                NownActions.ACTION_SESSION_CHANGED -> {
                    if (!sessionRepository.isActive()) {
                        lastForegroundPackage = null
                        cancelPendingOverlayExit()
                        overlayController.hide()
                    }
                    sessionRuntimeCoordinator.syncServiceState()
                    kickMonitor()
                }

                NownActions.ACTION_NOWN_UI_VISIBILITY -> {
                    handleNownUiVisibility(intent.getBooleanExtra(NownActions.EXTRA_VISIBLE, false))
                }

                NownActions.ACTION_FOREGROUND_PACKAGE -> {
                    val foregroundPackage = intent
                        .getStringExtra(NownActions.EXTRA_PACKAGE_NAME)
                        .orEmpty()
                    handleForegroundSignal(foregroundPackage, fromAccessibility = false)
                }
            }
        }
    }

    private val monitor = object : Runnable {
        override fun run() {
            evaluateForeground()
            scheduleNextMonitor()
        }
    }

    override fun onCreate() {
        super.onCreate()
        val container = (application as NownApplication).container
        sessionRepository = container.sessionRepository
        sessionRuntimeCoordinator = container.sessionRuntimeCoordinator
        settingsRepository = container.settingsRepository
        shouldBlockApp = container.shouldBlockApp
        deviceProfile = container.deviceProfile
        usageDetector = UsageStatsDetector(this)
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        accessibilityDetector = AccessibilityDetector(this)
        overlayController = BlockOverlayController(
            service = this,
            sessionRepository = sessionRepository,
            statsRepository = (application as NownApplication).container.statsRepository,
            onReturnHome = ::returnHome,
        )

        if (!receiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(NownActions.ACTION_SESSION_CHANGED)
                addAction(NownActions.ACTION_FOREGROUND_PACKAGE)
                addAction(NownActions.ACTION_NOWN_UI_VISIBILITY)
            }
            ContextCompat.registerReceiver(
                this,
                sessionReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            receiverRegistered = true
        }

        sessionRuntimeCoordinator.syncServiceState()
        kickMonitor()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!::overlayController.isInitialized) return
        if (!sessionRepository.isActive()) {
            sessionRepository.finishExpired()
            lastForegroundPackage = null
            cancelPendingOverlayExit()
            overlayController.hide()
            kickMonitor(IDLE_MONITOR_MS)
            return
        }

        val eventPackage = accessibilityDetector.eventPackage(event).orEmpty()
        if (eventPackage.isBlank() || eventPackage == packageName) {
            kickMonitor()
            return
        }

        handleForegroundSignal(
            packageName = eventPackage,
            fromAccessibility = event != null && event.eventType in FOREGROUND_EVENT_TYPES,
        )
        kickMonitor()
    }

    override fun onInterrupt() {
        kickMonitor()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        cancelPendingOverlayExit()
        if (::overlayController.isInitialized) overlayController.hide()
        unregisterSessionReceiver()
        super.onDestroy()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        handler.removeCallbacksAndMessages(null)
        cancelPendingOverlayExit()
        if (::overlayController.isInitialized) overlayController.hide()
        unregisterSessionReceiver()
        return super.onUnbind(intent)
    }

    private fun handleNownUiVisibility(visible: Boolean) {
        nownUiVisible = visible
        DeviceDiagnostics.event("nown_ui.visible", visible.toString())
        // The app that was blocked before Nown came to the front is stale either way:
        // while Nown is visible it is not on screen, and afterwards the next real
        // foreground signal decides. Keeping it would re-show the overlay over Nown.
        lastForegroundPackage = null
        cancelPendingOverlayExit()
        if (visible && ::overlayController.isInitialized) overlayController.hide()
        kickMonitor()
    }

    private fun handleForegroundSignal(packageName: String, fromAccessibility: Boolean) {
        if (!sessionRepository.isActive()) return
        if (nownUiVisible) return
        if (packageName.isBlank() || packageName == this.packageName) return

        when {
            shouldBlockApp(packageName) -> {
                cancelPendingOverlayExit()
                rememberForegroundSignal(packageName)
                if (!isBlockingSuppressed() && !overlayController.show(packageName)) {
                    performGlobalAction(GLOBAL_ACTION_HOME)
                }
            }

            packageName in homePackages -> {
                rememberForegroundSignal(packageName)
                requestOverlayExit(packageName)
            }

            fromAccessibility && packageName !in TRANSIENT_SYSTEM_PACKAGES -> {
                rememberForegroundSignal(packageName)
                requestOverlayExit(packageName)
            }

            !fromAccessibility && packageName !in TRANSIENT_SYSTEM_PACKAGES -> {
                rememberForegroundSignal(packageName)
                requestOverlayExit(packageName)
            }
        }
    }

    private fun evaluateForeground() {
        if (!::overlayController.isInitialized) return
        if (!sessionRepository.isActive()) {
            sessionRepository.finishExpired()
            lastForegroundPackage = null
            cancelPendingOverlayExit()
            overlayController.hide()
            return
        }

        if (nownUiVisible || settingsRepository.selectedPackages().isEmpty()) {
            cancelPendingOverlayExit()
            overlayController.hide()
            return
        }

        val detected = detectForegroundPackage()
        if (detected != null && detected != packageName && detected !in TRANSIENT_SYSTEM_PACKAGES) {
            lastForegroundPackage = detected
        }

        val candidate = when {
            detected != null && detected != packageName && detected !in TRANSIENT_SYSTEM_PACKAGES -> detected
            else -> lastForegroundPackage
        }

        if (candidate != null && shouldBlockApp(candidate)) {
            cancelPendingOverlayExit()
            if (!isBlockingSuppressed() && !overlayController.show(candidate)) {
                performGlobalAction(GLOBAL_ACTION_HOME)
            }
        } else if (overlayController.isShowing && candidate != null && candidate != packageName) {
            requestOverlayExit(candidate)
        }

        overlayController.updateTimer()
    }

    private fun detectForegroundPackage(): String? {
        val recentEventPackage = lastForegroundPackage
        if (!recentEventPackage.isNullOrBlank() &&
            SystemClock.elapsedRealtime() - lastForegroundSignalElapsed <= ACCESSIBILITY_SIGNAL_TRUST_MS
        ) {
            return recentEventPackage
        }

        usageDetector.latestForeground(USAGE_EVENT_LOOKBACK_MS)
            ?.packageName
            ?.takeIf { it != packageName }
            ?.let { return it }

        return accessibilityDetector.activeWindowPackage(
            excludedPackage = packageName,
            transientPackages = TRANSIENT_SYSTEM_PACKAGES,
        )
    }

    private fun rememberForegroundSignal(packageName: String) {
        lastForegroundPackage = packageName
        lastForegroundSignalElapsed = SystemClock.elapsedRealtime()
    }

    private fun kickMonitor(delayMs: Long = 0L) {
        handler.removeCallbacks(monitor)
        handler.postDelayed(monitor, delayMs)
    }

    private fun scheduleNextMonitor() {
        handler.removeCallbacks(monitor)
        handler.postDelayed(
            monitor,
            if (sessionRepository.isActive()) {
                deviceProfile.reliabilityProfile.accessibilityPollIntervalMs
            } else {
                IDLE_MONITOR_MS
            },
        )
    }

    private fun requestOverlayExit(packageName: String) {
        if (!::overlayController.isInitialized || !overlayController.isShowing) return
        if (packageName.isBlank() || packageName == this.packageName || packageName in TRANSIENT_SYSTEM_PACKAGES) return
        if (shouldBlockApp(packageName)) {
            cancelPendingOverlayExit()
            return
        }

        // Window transitions can arrive out of order (especially launcher -> app).
        // Do not tear down the blocker on a single signal; require the new foreground
        // package to remain valid briefly. This prevents a hide/show flash.
        if (pendingOverlayExitPackage == packageName) return
        pendingOverlayExitPackage = packageName
        handler.removeCallbacks(confirmOverlayExit)
        handler.postDelayed(confirmOverlayExit, OVERLAY_EXIT_CONFIRM_MS)
    }

    private fun cancelPendingOverlayExit() {
        pendingOverlayExitPackage = null
        handler.removeCallbacks(confirmOverlayExit)
    }

    private fun isBlockingSuppressed(): Boolean =
        SystemClock.elapsedRealtime() < suppressBlockingUntilElapsed

    private fun returnHome() {
        suppressBlockingUntilElapsed = SystemClock.elapsedRealtime() + HOME_TRANSITION_GRACE_MS
        cancelPendingOverlayExit()
        overlayController.hide()
        performGlobalAction(GLOBAL_ACTION_HOME)
        handler.postDelayed({ kickMonitor() }, HOME_TRANSITION_GRACE_MS)
    }

    private fun resolveHomePackages(): Set<String> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return runCatching {
            packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
                .mapNotNull { it.activityInfo?.packageName }
                .toSet()
        }.getOrDefault(emptySet())
    }

    private fun unregisterSessionReceiver() {
        if (!receiverRegistered) return
        runCatching { unregisterReceiver(sessionReceiver) }
        receiverRegistered = false
    }

    companion object {
        private const val IDLE_MONITOR_MS = 1_000L
        private const val HOME_TRANSITION_GRACE_MS = 650L
        private const val USAGE_EVENT_LOOKBACK_MS = 5_000L
        private const val ACCESSIBILITY_SIGNAL_TRUST_MS = 1_250L
        private const val OVERLAY_EXIT_CONFIRM_MS = 320L
        private const val EXIT_CONFIRM_LOOKBACK_MS = 2_000L

        private val FOREGROUND_EVENT_TYPES = setOf(
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            AccessibilityEvent.TYPE_WINDOWS_CHANGED,
        )

        private val TRANSIENT_SYSTEM_PACKAGES = setOf(
            "android",
            "com.android.systemui",
            "com.google.android.inputmethod.latin",
            "com.android.inputmethod.latin",
            "com.samsung.android.honeyboard",
            "com.swiftkey.languageprovider",
            "com.touchtype.swiftkey",
        )
    }
}
