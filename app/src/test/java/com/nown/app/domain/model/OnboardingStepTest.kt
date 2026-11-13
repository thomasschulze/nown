package com.nown.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OnboardingStepTest {
    private val standard = OnboardingStep.sequence(requiresHyperOsSetup = false)
    private val hyperOs = OnboardingStep.sequence(requiresHyperOsSetup = true)

    @Test
    fun `hyperos step is only part of the xiaomi sequence and comes before the permissions`() {
        assertEquals(
            listOf(OnboardingStep.INTRO, OnboardingStep.PUCK, OnboardingStep.GUARD, OnboardingStep.ACTIVITY),
            standard,
        )
        assertEquals(
            listOf(
                OnboardingStep.INTRO,
                OnboardingStep.PUCK,
                OnboardingStep.HYPEROS,
                OnboardingStep.GUARD,
                OnboardingStep.ACTIVITY,
            ),
            hyperOs,
        )
    }

    @Test
    fun `a step outside the sequence falls forward to the closest later step`() {
        assertEquals(OnboardingStep.GUARD, standard.coerce(OnboardingStep.HYPEROS))
        assertEquals(OnboardingStep.HYPEROS, hyperOs.coerce(OnboardingStep.HYPEROS))
        assertEquals(OnboardingStep.GUARD, standard.coerce(OnboardingStep.GUARD))
    }

    @Test
    fun `back goes one step earlier and ends at the intro`() {
        assertEquals(OnboardingStep.PUCK, hyperOs.previous(OnboardingStep.HYPEROS))
        assertEquals(OnboardingStep.HYPEROS, hyperOs.previous(OnboardingStep.GUARD))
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
    fun `a missing last step falls back to the last step of the sequence`() {
        val withNotifications = OnboardingStep.sequence(requiresHyperOsSetup = false, asksForNotifications = true)
        assertEquals(OnboardingStep.GUARD, withNotifications.coerce(OnboardingStep.HYPEROS))
        assertEquals(OnboardingStep.ACTIVITY, standard.coerce(OnboardingStep.NOTIFICATIONS))
    }

    @Test
    fun `next walks forward and ends after the last step`() {
        assertEquals(OnboardingStep.PUCK, standard.next(OnboardingStep.INTRO))
        assertNull(standard.next(OnboardingStep.ACTIVITY))
        assertEquals(OnboardingStep.HYPEROS, hyperOs.next(OnboardingStep.PUCK))
        assertEquals(OnboardingStep.GUARD, hyperOs.next(OnboardingStep.HYPEROS))
        assertNull(hyperOs.next(OnboardingStep.ACTIVITY))
    }

    @Test
    fun `next pending skips steps that are already done`() {
        val guardDone: (OnboardingStep) -> Boolean = { it == OnboardingStep.GUARD }

        assertEquals(OnboardingStep.ACTIVITY, hyperOs.nextPending(OnboardingStep.HYPEROS, guardDone))
        assertEquals(OnboardingStep.GUARD, hyperOs.nextPending(OnboardingStep.HYPEROS) { false })
    }

    @Test
    fun `next pending is null when every later step is done`() {
        assertNull(hyperOs.nextPending(OnboardingStep.HYPEROS) { true })
        assertNull(hyperOs.nextPending(OnboardingStep.ACTIVITY) { false })
    }
}
