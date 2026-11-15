package com.nown.app.domain.usecase

import com.nown.app.domain.model.OnboardingStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
    fun `missing puck wins over later setup requirements`() {
        assertEquals(
            StartSessionDestination.ONBOARDING_PUCK,
            resolveStartSessionDestination(
                hasSelectedApps = true,
                accessibilityEnabled = false,
                usageAccessGranted = false,
                nfcReady = false,
                hyperosReady = false,
            ),
        )
    }

    @Test
    fun `missing HyperOS setup wins over guard and activity requirements`() {
        assertEquals(
            StartSessionDestination.ONBOARDING_HYPEROS,
            resolveStartSessionDestination(
                hasSelectedApps = true,
                accessibilityEnabled = false,
                usageAccessGranted = false,
                nfcReady = true,
                hyperosReady = false,
            ),
        )
    }

    @Test
    fun `missing guard wins over activity access`() {
        assertEquals(
            StartSessionDestination.ONBOARDING_GUARD,
            resolveStartSessionDestination(
                hasSelectedApps = true,
                accessibilityEnabled = false,
                usageAccessGranted = false,
                nfcReady = true,
                hyperosReady = true,
            ),
        )
    }

    @Test
    fun `missing activity access is the last setup requirement`() {
        assertEquals(
            StartSessionDestination.ONBOARDING_ACTIVITY,
            resolveStartSessionDestination(
                hasSelectedApps = true,
                accessibilityEnabled = true,
                usageAccessGranted = false,
                nfcReady = true,
                hyperosReady = true,
            ),
        )
    }

    @Test
    fun `HyperOS setup is still required when the permissions are granted`() {
        assertEquals(
            StartSessionDestination.ONBOARDING_HYPEROS,
            resolveStartSessionDestination(
                hasSelectedApps = true,
                accessibilityEnabled = true,
                usageAccessGranted = true,
                nfcReady = true,
                hyperosReady = false,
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
    fun `onboarding destinations map to the expected steps`() {
        assertEquals(OnboardingStep.PUCK, StartSessionDestination.ONBOARDING_PUCK.onboardingStep())
        assertEquals(OnboardingStep.GUARD, StartSessionDestination.ONBOARDING_GUARD.onboardingStep())
        assertEquals(OnboardingStep.ACTIVITY, StartSessionDestination.ONBOARDING_ACTIVITY.onboardingStep())
        assertEquals(OnboardingStep.HYPEROS, StartSessionDestination.ONBOARDING_HYPEROS.onboardingStep())
        assertNull(StartSessionDestination.APP_PICKER.onboardingStep())
        assertNull(StartSessionDestination.CONFIRM.onboardingStep())
    }
}
