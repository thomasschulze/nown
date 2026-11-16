package com.nown.app.app

import com.nown.app.domain.model.UnusedAppRestrictionsState
import com.nown.app.domain.usecase.StartSessionDestination
import com.nown.app.testing.NownAppHarness
import com.nown.app.testing.protectionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The decisions behind Nown's main UI, on real SharedPreferences with faked Android queries. */
@RunWith(RobolectricTestRunner::class)
class NownAppControllerTest {
    private val harness = NownAppHarness()
    private val controller = harness.controller

    @Test
    fun `first launch opens onboarding until it is completed`() {
        assertEquals(NownScreen.ONBOARDING, controller.initialScreen())

        controller.completeOnboarding()

        assertEquals(NownScreen.DASHBOARD, controller.initialScreen())
    }

    @Test
    fun `confirming the start begins a session with the default duration`() {
        controller.setDefaultDurationMinutes(45)

        val started = controller.confirmStart() as StartConfirmation.Started

        assertEquals(45 * MINUTE, started.session.durationMillis)
        assertTrue(controller.isSessionActive())
        assertTrue(harness.anchorRunning)
    }

    @Test
    fun `confirming the start revalidates the prerequisites at that moment`() {
        // The dialog opened while everything was ready; then Presence Guard was turned off.
        harness.startDestination = StartSessionDestination.ONBOARDING_GUARD

        val confirmation = controller.confirmStart()

        assertEquals(StartConfirmation.Reroute(StartSessionDestination.ONBOARDING_GUARD), confirmation)
        assertFalse(controller.isSessionActive())
        assertNull(controller.storedSession())
    }

    @Test
    fun `starting a session does not change the default duration`() {
        controller.setDefaultDurationMinutes(45)
        controller.confirmStart()
        controller.endSession()

        assertEquals(45, controller.defaultDurationMinutes())
    }

    @Test
    fun `ending a session records it and stops the anchor`() {
        controller.confirmStart()

        controller.endSession()

        assertFalse(controller.isSessionActive())
        assertFalse(harness.anchorRunning)
        assertEquals(1, controller.stats().sessions)
    }

    @Test
    fun `emergency unlock ends the running session`() {
        controller.confirmStart()

        controller.emergencyUnlock()

        assertNull(controller.storedSession())
        assertEquals(1, controller.stats().sessions)
    }

    @Test
    fun `an expired session is finished once`() {
        val session = (controller.confirmStart() as StartConfirmation.Started).session

        assertFalse(controller.finishExpiredSession(session.endMillis - 1))
        assertTrue(controller.finishExpiredSession(session.endMillis))
        assertFalse(controller.finishExpiredSession(session.endMillis))
        assertNull(controller.activeSession(session.endMillis))
    }

    @Test
    fun `session reads distinguish stored, running and remaining time`() {
        val session = (controller.confirmStart() as StartConfirmation.Started).session

        assertEquals(session, controller.activeSession(session.endMillis - 1))
        assertEquals(MINUTE, controller.remainingMillis(session.endMillis - MINUTE))
        assertNull(controller.activeSession(session.endMillis))
        assertEquals(session, controller.storedSession())
    }

    @Test
    fun `opening the autostart screen invalidates the previous confirmation`() {
        controller.confirmAutostart()
        assertTrue(harness.settings.hyperOsAutostartConfirmed())

        controller.reviewAutostart()

        assertFalse(harness.settings.hyperOsAutostartConfirmed())
    }

    @Test
    fun `cleaning the selection drops uninstalled and protected apps`() {
        harness.installedPackages = setOf(CHAT, DIALER)
        harness.protectedPackages = setOf(DIALER)

        assertEquals(setOf(CHAT), controller.cleanSelection(setOf(CHAT, VIDEO, DIALER)))
    }

    @Test
    fun `selection and duration are persisted`() {
        controller.setSelectedPackages(setOf(CHAT))
        controller.setDefaultDurationMinutes(90)

        assertEquals(setOf(CHAT), controller.selectedPackages())
        assertEquals(90, controller.defaultDurationMinutes())
    }

    @Test
    fun `reads pass through protection, start routing and the paired puck`() {
        harness.protection = protectionStatus(usageAccessGranted = false)

        assertFalse(controller.protection().usageAccessGranted)
        assertEquals(StartSessionDestination.CONFIRM, controller.startDestination())
        assertEquals(NownAppHarness.PUCK_ID, controller.pairedPuckId())
    }

    @Test
    fun `the unused-app recommendation is checked on request only`() {
        assertEquals(0, harness.unusedAppChecks)

        controller.refreshUnusedAppRestrictions()

        assertEquals(1, harness.unusedAppChecks)
        assertEquals(UnusedAppRestrictionsState.DISABLED, controller.unusedAppRestrictions.value)
    }

    private companion object {
        const val MINUTE = 60_000L
        const val CHAT = "com.example.chat"
        const val VIDEO = "com.example.video"
        const val DIALER = "com.android.dialer"
    }
}
