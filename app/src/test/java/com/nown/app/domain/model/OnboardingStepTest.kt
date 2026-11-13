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
    fun `a step outside the sequence falls back to the last step`() {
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
}
