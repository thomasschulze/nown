package com.nown.app.app

import com.nown.app.domain.model.PendingUiAction
import com.nown.app.domain.usecase.StartSessionDestination
import com.nown.app.domain.usecase.onboardingScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NownUiStateTest {
    @Test
    fun `start routing updates one typed navigation state`() {
        val state = NownUiState(NownScreen.DASHBOARD)

        state.routeStartDestination(StartSessionDestination.APP_PICKER)
        assertEquals(NownScreen.APP_PICKER, state.screen)
        assertNull(state.dialog)

        state.routeStartDestination(StartSessionDestination.ONBOARDING_HYPEROS)
        assertEquals(NownScreen.ONBOARDING, state.screen)
        assertEquals(4, state.onboardingStartScreen)
        assertNull(state.dialog)

        state.routeStartDestination(StartSessionDestination.CONFIRM)
        assertEquals(NownDialog.START_CONFIRM, state.dialog)
    }

    @Test
    fun `pending start confirmation reuses current start routing`() {
        val state = NownUiState(NownScreen.SETTINGS)

        state.consumePendingAction(
            action = PendingUiAction.START_CONFIRM,
            sessionActive = false,
            currentStartDestination = { StartSessionDestination.ONBOARDING_ACTIVITY },
        )

        assertEquals(NownScreen.ONBOARDING, state.screen)
        assertEquals(3, state.onboardingStartScreen)
        assertNull(state.dialog)
    }

    @Test
    fun `pending end confirmation only opens during active session`() {
        val state = NownUiState(NownScreen.SETTINGS)

        state.consumePendingAction(
            action = PendingUiAction.END_CONFIRM,
            sessionActive = false,
            currentStartDestination = { StartSessionDestination.CONFIRM },
        )
        assertEquals(NownScreen.SETTINGS, state.screen)
        assertNull(state.dialog)

        state.consumePendingAction(
            action = PendingUiAction.END_CONFIRM,
            sessionActive = true,
            currentStartDestination = { StartSessionDestination.CONFIRM },
        )
        assertEquals(NownScreen.DASHBOARD, state.screen)
        assertEquals(NownDialog.END_CONFIRM, state.dialog)
    }

    @Test
    fun `dialog reconciliation removes impossible confirmations`() {
        val state = NownUiState(NownScreen.DASHBOARD)

        state.routeStartDestination(StartSessionDestination.CONFIRM)
        state.reconcileDialogWithSession(sessionActive = true)
        assertNull(state.dialog)

        state.consumePendingAction(
            action = PendingUiAction.END_CONFIRM,
            sessionActive = true,
            currentStartDestination = { StartSessionDestination.CONFIRM },
        )
        state.reconcileDialogWithSession(sessionActive = false)
        assertNull(state.dialog)
    }

    @Test
    fun `finishing onboarding resets onboarding entry point`() {
        val state = NownUiState(NownScreen.DASHBOARD)
        state.routeStartDestination(StartSessionDestination.ONBOARDING_HYPEROS)

        state.finishOnboarding()

        assertEquals(NownScreen.DASHBOARD, state.screen)
        assertEquals(0, state.onboardingStartScreen)
    }

    @Test
    fun `cold NFC guard request reaches confirmation when guard is now enabled`() {
        val state = NownUiState(NownScreen.DASHBOARD)

        state.consumePendingAction(
            action = PendingUiAction.ONBOARDING_GUARD,
            sessionActive = false,
            currentStartDestination = { StartSessionDestination.CONFIRM },
        )

        assertEquals(NownScreen.DASHBOARD, state.screen)
        assertEquals(NownDialog.START_CONFIRM, state.dialog)
    }

    @Test
    fun `every pending start request uses the current prerequisite destination`() {
        val startActions = PendingUiAction.entries.filter { it != PendingUiAction.END_CONFIRM }
        for (action in startActions) {
            for (destination in StartSessionDestination.entries) {
                val state = NownUiState(NownScreen.SETTINGS)
                var reads = 0
                state.consumePendingAction(
                    action = action,
                    sessionActive = false,
                    currentStartDestination = { reads++; destination },
                )

                assertEquals("$action -> $destination reads current prerequisites", 1, reads)
                when (destination) {
                    StartSessionDestination.CONFIRM -> {
                        assertEquals(NownScreen.DASHBOARD, state.screen)
                        assertEquals(NownDialog.START_CONFIRM, state.dialog)
                    }
                    StartSessionDestination.APP_PICKER -> {
                        assertEquals(NownScreen.APP_PICKER, state.screen)
                        assertNull(state.dialog)
                    }
                    else -> {
                        assertEquals(NownScreen.ONBOARDING, state.screen)
                        assertEquals(destination.onboardingScreen(), state.onboardingStartScreen)
                        assertNull(state.dialog)
                    }
                }
            }
        }
    }

    @Test
    fun `stale start requests cannot open setup or start confirmation during a session`() {
        for (action in PendingUiAction.entries.filter { it != PendingUiAction.END_CONFIRM }) {
            val state = NownUiState(NownScreen.SETTINGS)
            state.routeStartDestination(StartSessionDestination.CONFIRM)
            state.consumePendingAction(
                action = action,
                sessionActive = true,
                currentStartDestination = { error("Active sessions must not re-enter start setup") },
            )

            assertEquals(NownScreen.DASHBOARD, state.screen)
            assertNull(state.dialog)
        }
    }

    @Test
    fun `end request does not evaluate start prerequisites`() {
        val state = NownUiState(NownScreen.DASHBOARD)
        state.consumePendingAction(
            action = PendingUiAction.END_CONFIRM,
            sessionActive = true,
            currentStartDestination = { error("Ending must not depend on start prerequisites") },
        )
        assertEquals(NownDialog.END_CONFIRM, state.dialog)
    }
    @Test
    fun `cancelled or replaced confirmation cannot commit a delayed readiness result`() {
        val state = NownUiState(NownScreen.DASHBOARD)
        state.routeStartDestination(StartSessionDestination.CONFIRM)
        val original = state.dialogRevision
        assertEquals(true, state.isCurrentStartConfirmation(original))
        state.dismissDialog()
        assertEquals(false, state.isCurrentStartConfirmation(original))
        state.routeStartDestination(StartSessionDestination.CONFIRM)
        assertEquals(false, state.isCurrentStartConfirmation(original))
        assertEquals(true, state.isCurrentStartConfirmation(state.dialogRevision))
    }
}
