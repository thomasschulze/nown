package com.nown.app.app

import com.nown.app.domain.model.PendingUiAction
import com.nown.app.domain.usecase.StartSessionDestination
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
}
