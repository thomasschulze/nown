package com.nown.app.domain.usecase

import com.nown.app.domain.model.OnboardingStep
import com.nown.app.testing.protectionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StartSessionFlowTest {
    /** Nothing is set up: no puck, no HyperOS requirements, no permissions. */
    private val nothingReady = protectionStatus(
        accessibilityEnabled = false,
        usageAccessGranted = false,
        nfcEnabled = false,
        hasPairedPuck = false,
        requiresHyperOsSetup = true,
        batteryUnrestricted = false,
        hyperOsAutostartConfirmed = false,
    )

    @Test
    fun `no selected apps always opens picker first`() {
        assertEquals(
            StartSessionDestination.APP_PICKER,
            resolveStartSessionDestination(hasSelectedApps = false, protection = nothingReady),
        )
    }

    @Test
    fun `missing puck wins over later setup requirements`() {
        assertEquals(
            StartSessionDestination.ONBOARDING_PUCK,
            resolveStartSessionDestination(hasSelectedApps = true, protection = nothingReady),
        )
    }

    @Test
    fun `a puck that cannot be read right now routes to the puck step`() {
        assertEquals(
            StartSessionDestination.ONBOARDING_PUCK,
            resolveStartSessionDestination(hasSelectedApps = true, protection = protectionStatus(nfcEnabled = false)),
        )
        assertEquals(
            StartSessionDestination.ONBOARDING_PUCK,
            resolveStartSessionDestination(
                hasSelectedApps = true,
                protection = protectionStatus(hasPairedPuck = false),
            ),
        )
    }

    @Test
    fun `a recognized puck tap counts as a ready puck`() {
        val nfcReadStale = protectionStatus(nfcEnabled = false, hasPairedPuck = false)

        assertEquals(
            StartSessionDestination.CONFIRM,
            resolveStartSessionDestination(hasSelectedApps = true, protection = nfcReadStale.afterPuckTap()),
        )
        assertEquals(
            StartSessionDestination.ONBOARDING_HYPEROS,
            resolveStartSessionDestination(hasSelectedApps = true, protection = nothingReady.afterPuckTap()),
        )
    }

    @Test
    fun `missing HyperOS setup wins over guard and activity requirements`() {
        assertEquals(
            StartSessionDestination.ONBOARDING_HYPEROS,
            resolveStartSessionDestination(
                hasSelectedApps = true,
                protection = nothingReady.copy(nfcEnabled = true, hasPairedPuck = true),
            ),
        )
    }

    @Test
    fun `missing guard wins over activity access`() {
        assertEquals(
            StartSessionDestination.ONBOARDING_GUARD,
            resolveStartSessionDestination(
                hasSelectedApps = true,
                protection = protectionStatus(accessibilityEnabled = false, usageAccessGranted = false),
            ),
        )
    }

    @Test
    fun `missing activity access is the last setup requirement`() {
        assertEquals(
            StartSessionDestination.ONBOARDING_ACTIVITY,
            resolveStartSessionDestination(
                hasSelectedApps = true,
                protection = protectionStatus(usageAccessGranted = false),
            ),
        )
    }

    @Test
    fun `HyperOS setup is still required when the permissions are granted`() {
        assertEquals(
            StartSessionDestination.ONBOARDING_HYPEROS,
            resolveStartSessionDestination(
                hasSelectedApps = true,
                protection = protectionStatus(requiresHyperOsSetup = true, hyperOsAutostartConfirmed = false),
            ),
        )
        assertEquals(
            StartSessionDestination.ONBOARDING_HYPEROS,
            resolveStartSessionDestination(
                hasSelectedApps = true,
                protection = protectionStatus(requiresHyperOsSetup = true, batteryUnrestricted = false),
            ),
        )
    }

    @Test
    fun `HyperOS requirements never block a non-Xiaomi device`() {
        assertEquals(
            StartSessionDestination.CONFIRM,
            resolveStartSessionDestination(
                hasSelectedApps = true,
                protection = protectionStatus(batteryUnrestricted = false, hyperOsAutostartConfirmed = false),
            ),
        )
    }

    @Test
    fun `optional notifications never block a start`() {
        assertEquals(
            StartSessionDestination.CONFIRM,
            resolveStartSessionDestination(
                hasSelectedApps = true,
                protection = protectionStatus(notificationsAllowed = false),
            ),
        )
    }

    @Test
    fun `all prerequisites lead to confirmation`() {
        assertEquals(
            StartSessionDestination.CONFIRM,
            resolveStartSessionDestination(hasSelectedApps = true, protection = protectionStatus()),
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
