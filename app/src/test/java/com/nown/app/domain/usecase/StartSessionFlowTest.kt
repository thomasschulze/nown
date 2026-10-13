package com.nown.app.domain.usecase

import com.nown.app.domain.model.PendingUiAction
import org.junit.Assert.assertEquals
import org.junit.Test

class StartSessionFlowTest {
    @Test
    fun `no selected apps always opens picker first`() {
        assertEquals(
            StartSessionDestination.APP_PICKER,
            resolveStartSessionDestination(
                hasSelectedApps = false,
                accessibilityEnabled = false,
                usageAccessGranted = false,
                nfcReady = false,
                hyperosReady = false,
            ),
        )
    }

    @Test
    fun `missing setup follows deterministic order`() {
        assertEquals(
            StartSessionDestination.ONBOARDING_PUCK,
            resolveStartSessionDestination(true, false, false, false, false),
        )
        assertEquals(
            StartSessionDestination.ONBOARDING_GUARD,
            resolveStartSessionDestination(true, false, false, true, false),
        )
        assertEquals(
            StartSessionDestination.ONBOARDING_ACTIVITY,
            resolveStartSessionDestination(true, true, false, true, false),
        )
        assertEquals(
            StartSessionDestination.ONBOARDING_HYPEROS,
            resolveStartSessionDestination(true, true, true, true, false),
        )
    }

    @Test
    fun `all prerequisites lead to confirmation`() {
        assertEquals(
            StartSessionDestination.CONFIRM,
            resolveStartSessionDestination(true, true, true, true, true),
        )
    }

    @Test
    fun `hyperos onboarding maps to step four and persisted action`() {
        assertEquals(4, StartSessionDestination.ONBOARDING_HYPEROS.onboardingScreen())
        assertEquals(
            PendingUiAction.ONBOARDING_HYPEROS,
            StartSessionDestination.ONBOARDING_HYPEROS.pendingUiAction(),
        )
    }
}
