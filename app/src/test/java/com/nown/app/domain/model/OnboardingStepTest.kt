package com.nown.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OnboardingStepTest {
    private val standard = OnboardingStep.sequence(requiresHyperOsSetup = false)
    private val hyperOs = OnboardingStep.sequence(requiresHyperOsSetup = true)

    @Test
    fun `hyperos step is only part of the xiaomi sequence and comes last`() {
        assertEquals(
            listOf(OnboardingStep.INTRO, OnboardingStep.PUCK, OnboardingStep.GUARD, OnboardingStep.ACTIVITY),
            standard,
        )
        assertEquals(standard + OnboardingStep.HYPEROS, hyperOs)
    }

    @Test
    fun `a step outside the sequence falls back to the closest earlier step`() {
        assertEquals(OnboardingStep.ACTIVITY, standard.coerce(OnboardingStep.HYPEROS))
        assertEquals(OnboardingStep.HYPEROS, hyperOs.coerce(OnboardingStep.HYPEROS))
        assertEquals(OnboardingStep.GUARD, standard.coerce(OnboardingStep.GUARD))
    }

    @Test
    fun `back goes one step earlier and ends at the intro`() {
        assertEquals(OnboardingStep.ACTIVITY, hyperOs.previous(OnboardingStep.HYPEROS))
        assertEquals(OnboardingStep.INTRO, standard.previous(OnboardingStep.PUCK))
        assertNull(standard.previous(OnboardingStep.INTRO))
    }

    @Test
    fun `notifications step is optional and comes last`() {
        assertEquals(
            standard + OnboardingStep.NOTIFICATIONS,
            OnboardingStep.sequence(requiresHyperOsSetup = false, asksForNotifications = true),
        )
        assertEquals(
            hyperOs + OnboardingStep.NOTIFICATIONS,
            OnboardingStep.sequence(requiresHyperOsSetup = true, asksForNotifications = true),
        )
    }

    @Test
    fun `hyperos target without hyperos step falls back to app activity even with notifications`() {
        val withNotifications = OnboardingStep.sequence(requiresHyperOsSetup = false, asksForNotifications = true)
        assertEquals(OnboardingStep.ACTIVITY, withNotifications.coerce(OnboardingStep.HYPEROS))
        assertEquals(OnboardingStep.ACTIVITY, standard.coerce(OnboardingStep.NOTIFICATIONS))
    }

    @Test
    fun `next walks forward and ends after the last step`() {
        assertEquals(OnboardingStep.PUCK, standard.next(OnboardingStep.INTRO))
        assertNull(standard.next(OnboardingStep.ACTIVITY))
        assertEquals(OnboardingStep.HYPEROS, hyperOs.next(OnboardingStep.ACTIVITY))
        assertNull(hyperOs.next(OnboardingStep.HYPEROS))
    }
}
