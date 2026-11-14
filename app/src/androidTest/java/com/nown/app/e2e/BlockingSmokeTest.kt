package com.nown.app.e2e

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.NotificationManager
import android.app.UiAutomation
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.nown.app.R
import com.nown.app.app.MainActivity
import com.nown.app.app.NownApplication
import com.nown.app.blocking.service.NownAccessibilityService
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * End-to-end smoke test on an emulator: real Accessibility service, real block
 * overlay, real foreground service and notification.
 *
 * Emulators have no NFC, so the session is started through the coordinator
 * instead of the puck or the dashboard; everything after that runs through the
 * production blocking engine. Permissions are granted with shell commands.
 */
@RunWith(AndroidJUnit4::class)
class BlockingSmokeTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    // Without this flag UiAutomation would suspend every other accessibility
    // service, including Nown's, while the test runs.
    private val uiAutomation: UiAutomation =
        instrumentation.getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)

    private val context: Context = instrumentation.targetContext
    private val container get() = (context.applicationContext as NownApplication).container
    private lateinit var target: String

    @Before
    fun setUp() {
        uiAutomation.serviceInfo = uiAutomation.serviceInfo.apply {
            flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        }

        val pkg = context.packageName
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            shell("pm grant $pkg android.permission.POST_NOTIFICATIONS")
        }
        shell("appops set $pkg GET_USAGE_STATS allow")
        shell("settings put secure enabled_accessibility_services $pkg/${NownAccessibilityService::class.java.name}")
        shell("settings put secure accessibility_enabled 1")

        target = blockableTargetApp()
        container.settingsRepository.setSelectedPackages(setOf(target))
        container.settingsRepository.setOnboardingCompleted(true)

        assertTrue(
            "Accessibility and usage access must be granted: ${container.protectionStatusReader.read()}",
            waitUntil(10_000) { container.protectionStatusReader.read().detectionReady },
        )
        Log.i(TAG, "Target app: $target")
    }

    @After
    fun tearDown() {
        instrumentation.runOnMainSync { container.sessionRuntimeCoordinator.finish() }
        shell("am force-stop $target")
        shell("settings delete secure enabled_accessibility_services")
    }

    @Test
    fun selectedAppIsBlockedDuringSessionAndUsableAfterwards() {
        ActivityScenario.launch(MainActivity::class.java).use {
            instrumentation.runOnMainSync { container.sessionRuntimeCoordinator.start(5) }

            // Android 12+ may defer a foreground-service notification by up to 10 s
            // (the service is already foreground, the notification only becomes visible later).
            val notificationShown = waitUntil(NOTIFICATION_TIMEOUT_MS) { sessionNotificationShown() }
            assertTrue(
                "The session notification is posted (session active=${container.sessionRepository.isActive()}, " +
                    "notifications allowed=${container.protectionStatusReader.read().notificationsAllowed}, " +
                    "notifications=${activeNotificationChannels()})\n" +
                    shell("dumpsys activity services ${context.packageName}").take(2_000),
                notificationShown,
            )

            launch(target)
            assertTrue(
                "The block overlay covers the selected app $target (windows=${windowSummary()})",
                waitUntil(20_000) { overlayNodes(context.getString(R.string.nfc_tap_hint)).isNotEmpty() },
            )

            overlayNodes(context.getString(R.string.back_to_home)).first()
                .performAction(AccessibilityNodeInfo.ACTION_CLICK)
            assertTrue(
                "Close hides the overlay",
                waitUntil(5_000) { overlayNodes(context.getString(R.string.nfc_tap_hint)).isEmpty() },
            )

            instrumentation.runOnMainSync { container.sessionRuntimeCoordinator.finish() }
            assertTrue(
                "Ending the session removes the notification",
                waitUntil(10_000) { !sessionNotificationShown() },
            )

            launch(target)
            assertFalse(
                "No overlay once the session has ended",
                waitUntil(5_000) { overlayNodes(context.getString(R.string.nfc_tap_hint)).isNotEmpty() },
            )
        }
    }

    /** A launcher app the blocking policy is allowed to block, preferring stock apps. */
    private fun blockableTargetApp(): String {
        val launchable = context.packageManager
            .queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.activityInfo.packageName }
            .distinct()
        val preferred = listOf(
            "com.android.chrome",
            "com.google.android.contacts",
            "com.android.contacts",
            "com.google.android.documentsui",
            "com.android.documentsui",
        )
        return (preferred.filter { it in launchable } + launchable)
            .firstOrNull { it != context.packageName && container.appRepository.isBlockablePackage(it) }
            ?: error("No blockable launcher app on this device: $launchable")
    }

    private fun launch(packageName: String) {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: error("$packageName has no launch intent")
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
    }

    private fun sessionNotificationShown(): Boolean = SESSION_CHANNEL_ID in activeNotificationChannels()

    private fun activeNotificationChannels(): List<String> =
        context.getSystemService(NotificationManager::class.java)
            .activeNotifications
            .map { it.notification.channelId.orEmpty() }

    private fun windowSummary(): String =
        uiAutomation.windows.joinToString { "${it.type}:${it.root?.packageName}" }

    /** Nodes with [text] in Nown's accessibility overlay window, which the app beneath cannot fake. */
    private fun overlayNodes(text: String): List<AccessibilityNodeInfo> =
        uiAutomation.windows
            .filter { it.type == AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY }
            .flatMap { window -> window.root?.findAccessibilityNodeInfosByText(text).orEmpty() }

    private fun shell(command: String): String =
        ParcelFileDescriptor.AutoCloseInputStream(uiAutomation.executeShellCommand(command))
            .bufferedReader()
            .use { it.readText() }

    private fun waitUntil(timeoutMs: Long, condition: () -> Boolean): Boolean {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < deadline) {
            if (runCatching(condition).getOrDefault(false)) return true
            Thread.sleep(250)
        }
        return runCatching(condition).getOrDefault(false)
    }

    private companion object {
        // SessionForegroundService's notification channel.
        const val SESSION_CHANNEL_ID = "nown_active_session"
        const val TAG = "BlockingSmokeTest"
        const val NOTIFICATION_TIMEOUT_MS = 20_000L
    }
}
