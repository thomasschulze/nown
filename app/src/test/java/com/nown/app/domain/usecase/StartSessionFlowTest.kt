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
                unusedAppRestrictionsReady = false,
            ),
        )
    }

    @Test
    fun `missing puck wins over later setup requirements`() {
        assertEquals(
            StartSessionDestination.ONBOARDING_PUCK,
            resolveStartSessionDestination(
                hasSelectedApps = true,
                accessibilityEnabled = false,
                usageAccessGranted = false,
                nfcReady = false,
                hyperosReady = false,
                unusedAppRestrictionsReady = false,
            ),
        )
    }

    @Test
    fun `missing guard wins over activity and HyperOS requirements`() {
        assertEquals(
            StartSessionDestination.ONBOARDING_GUARD,
            resolveStartSessionDestination(
                hasSelectedApps = true,
                accessibilityEnabled = false,
                usageAccessGranted = false,
                nfcReady = true,
                hyperosReady = false,
                unusedAppRestrictionsReady = false,
            ),
        )
    }

    @Test
    fun `missing activity access wins over HyperOS requirement`() {
        assertEquals(
            StartSessionDestination.ONBOARDING_ACTIVITY,
            resolveStartSessionDestination(
                hasSelectedApps = true,
                accessibilityEnabled = true,
                usageAccessGranted = false,
                nfcReady = true,
                hyperosReady = false,
                unusedAppRestrictionsReady = false,
            ),
        )
    }

    @Test
    fun `HyperOS setup is required only after common prerequisites are ready`() {
        assertEquals(
            StartSessionDestination.ONBOARDING_HYPEROS,
            resolveStartSessionDestination(
                hasSelectedApps = true,
                accessibilityEnabled = true,
                usageAccessGranted = true,
                nfcReady = true,
                hyperosReady = false,
                unusedAppRestrictionsReady = false,
            ),
        )
    }

    @Test
    fun `all prerequisites lead to confirmation`() {
        assertEquals(
            StartSessionDestination.CONFIRM,
            resolveStartSessionDestination(
                hasSelectedApps = true,
                accessibilityEnabled = true,
                usageAccessGranted = true,
                nfcReady = true,
                hyperosReady = true,
            ),
        )
    }

    @Test
    fun `onboarding destinations map to the expected screens`() {
        assertEquals(5, StartSessionDestination.ONBOARDING_UNUSED_APPS.onboardingScreen())
        assertEquals(1, StartSessionDestination.ONBOARDING_PUCK.onboardingScreen())
        assertEquals(2, StartSessionDestination.ONBOARDING_GUARD.onboardingScreen())
        assertEquals(3, StartSessionDestination.ONBOARDING_ACTIVITY.onboardingScreen())
        assertEquals(4, StartSessionDestination.ONBOARDING_HYPEROS.onboardingScreen())
        assertEquals(null, StartSessionDestination.APP_PICKER.onboardingScreen())
        assertEquals(null, StartSessionDestination.CONFIRM.onboardingScreen())
    }

    @Test
    fun `every start destination maps to the expected pending UI action`() {
        val expected = mapOf(
            StartSessionDestination.APP_PICKER to PendingUiAction.APP_PICKER,
            StartSessionDestination.ONBOARDING_PUCK to PendingUiAction.ONBOARDING_PUCK,
            StartSessionDestination.ONBOARDING_GUARD to PendingUiAction.ONBOARDING_GUARD,
            StartSessionDestination.ONBOARDING_ACTIVITY to PendingUiAction.ONBOARDING_ACTIVITY,
            StartSessionDestination.ONBOARDING_HYPEROS to PendingUiAction.ONBOARDING_HYPEROS,
            StartSessionDestination.ONBOARDING_UNUSED_APPS to PendingUiAction.ONBOARDING_UNUSED_APPS,
            StartSessionDestination.CONFIRM to PendingUiAction.START_CONFIRM,
        )

        expected.forEach { (destination, action) ->
            assertEquals(action, destination.pendingUiAction())
        }
    }
    @Test
    fun `unused app restrictions block start after earlier prerequisites are ready`() {
        assertEquals(
            StartSessionDestination.ONBOARDING_UNUSED_APPS,
            resolveStartSessionDestination(
                hasSelectedApps = true,
                accessibilityEnabled = true,
                usageAccessGranted = true,
                nfcReady = true,
                hyperosReady = true,
                unusedAppRestrictionsReady = false,
            ),
        )
    }

    @Test
    fun `restoring unused app protection allows the same start route`() {
        assertEquals(
            StartSessionDestination.CONFIRM,
            resolveStartSessionDestination(
                hasSelectedApps = true,
                accessibilityEnabled = true,
                usageAccessGranted = true,
                nfcReady = true,
                hyperosReady = true,
                unusedAppRestrictionsReady = true,
            ),
        )
    }
}
