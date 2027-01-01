package com.nown.app.app

import com.nown.app.domain.model.UnusedAppRestrictionsState
import com.nown.app.domain.usecase.StartSessionDestination
import com.nown.app.testing.NownAppHarness
import com.nown.app.testing.protectionStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The decisions behind Nown's main UI, on real SharedPreferences with faked Android queries. */
@OptIn(ExperimentalCoroutinesApi::class)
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
        assertNull(controller.currentState().storedSession)
    }

    @Test
    fun `starting a session does not change the default duration`() {
        controller.setDefaultDurationMinutes(45)
        controller.confirmStart()
        controller.endSession()

        assertEquals(45, controller.currentState().defaultDurationMinutes)
    }

    @Test
    fun `ending a session records it and stops the anchor`() {
        controller.confirmStart()

        controller.endSession()

        assertFalse(controller.isSessionActive())
        assertFalse(harness.anchorRunning)
        assertEquals(1, controller.currentState().stats.sessions)
    }

    @Test
    fun `emergency unlock ends the running session`() {
        controller.confirmStart()

        controller.emergencyUnlock()

        assertNull(controller.currentState().storedSession)
        assertEquals(1, controller.currentState().stats.sessions)
    }

    @Test
    fun `an expired session is finished once`() {
        val session = (controller.confirmStart() as StartConfirmation.Started).session

        assertFalse(controller.finishExpiredSession(session.endMillis - 1))
        assertTrue(controller.finishExpiredSession(session.endMillis))
        assertFalse(controller.finishExpiredSession(session.endMillis))
        assertNull(controller.currentState().storedSession)
    }

    @Test
    fun `an expired session stays in the state until it is finished`() {
        val session = (controller.confirmStart() as StartConfirmation.Started).session

        // Keeps the countdown alive, so the UI notices the expiry and finishes it.
        assertEquals(session, controller.currentState().storedSession)
        assertFalse(session.isActiveAt(session.endMillis))

        controller.finishExpiredSession(session.endMillis)
        assertNull(controller.currentState().storedSession)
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

        assertEquals(setOf(CHAT), controller.currentState().selectedPackages)
        assertEquals(90, controller.currentState().defaultDurationMinutes)
    }

    @Test
    fun `reads pass through protection, start routing and the paired puck`() {
        harness.protection = protectionStatus(usageAccessGranted = false)

        assertFalse(controller.currentState().protection.usageAccessGranted)
        assertEquals(StartSessionDestination.CONFIRM, controller.startDestination())
        assertEquals(NownAppHarness.PUCK_ID, controller.currentState().pairedPuckId)
    }

    @Test
    fun `the unused-app recommendation is checked on request only`() {
        assertEquals(0, harness.unusedAppChecks)

        controller.refreshUnusedAppRestrictions()

        assertEquals(1, harness.unusedAppChecks)
        assertEquals(UnusedAppRestrictionsState.DISABLED, controller.unusedAppRestrictions.value)
    }

    @Test
    fun `the state follows every stored change without a refresh`() = collectingState { states ->
        controller.setSelectedPackages(setOf(CHAT))
        assertEquals(setOf(CHAT), states.last().selectedPackages)

        controller.setDefaultDurationMinutes(90)
        assertEquals(90, states.last().defaultDurationMinutes)

        val session = (controller.confirmStart() as StartConfirmation.Started).session
        assertEquals(session, states.last().storedSession)
        assertEquals(0L, states.last().systemRevision)
    }

    @Test
    fun `a session the service finishes shows as ended with its stats`() = collectingState { states ->
        val session = (controller.confirmStart() as StartConfirmation.Started).session

        // The foreground service finishes an expired session through the same coordinator.
        harness.coordinator.finishExpired(session.endMillis)

        assertNull(states.last().storedSession)
        assertEquals(1, states.last().stats.sessions)
    }

    @Test
    fun `a blocked attempt shows in the stats`() = collectingState { states ->
        harness.stats.incrementBlockedAttempt()

        assertEquals(1, states.last().stats.blockedAttempts)
    }

    @Test
    fun `system changes are read again on refresh`() = collectingState { states ->
        harness.protection = protectionStatus(usageAccessGranted = false)
        assertTrue(states.last().protection.usageAccessGranted)

        controller.refreshSystem()

        assertFalse(states.last().protection.usageAccessGranted)
        assertEquals(1L, states.last().systemRevision)
    }

    @Test
    fun `the first emitted state is the current state`() = collectingState { states ->
        assertEquals(listOf(controller.currentState()), states)
    }

    @Test
    fun `nothing is read while nobody collects`() = runTest {
        val harness = NownAppHarness(StandardTestDispatcher(testScheduler))
        val reads = harness.protectionReads

        // The blocker writes while Nown is in the background.
        repeat(3) { harness.stats.incrementBlockedAttempt() }
        harness.controller.refreshSystem()
        advanceUntilIdle()

        assertEquals(reads, harness.protectionReads)
    }

    @Test
    fun `reads run on the read dispatcher`() = runTest {
        val harness = NownAppHarness(StandardTestDispatcher(testScheduler))
        val states = mutableListOf<NownAppState>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { harness.controller.state.toList(states) }

        harness.settings.setDefaultDurationMinutes(90)
        // Queued on the read dispatcher, not read in the writer's call.
        assertTrue(states.none { it.defaultDurationMinutes == 90 })

        // advanceUntilIdle() leaves work started in backgroundScope alone.
        runCurrent()
        assertEquals(90, states.last().defaultDurationMinutes)
    }

    /** Collects [NownAppController.state] eagerly, so each change is visible right after it. */
    private fun collectingState(block: suspend TestScope.(List<NownAppState>) -> Unit) = runTest {
        val states = mutableListOf<NownAppState>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { controller.state.toList(states) }
        block(states)
    }

    private companion object {
        const val MINUTE = 60_000L
        const val CHAT = "com.example.chat"
        const val VIDEO = "com.example.video"
        const val DIALER = "com.android.dialer"
    }
}
