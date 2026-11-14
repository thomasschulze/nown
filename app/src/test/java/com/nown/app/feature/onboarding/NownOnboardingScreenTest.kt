package com.nown.app.feature.onboarding

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.nown.app.R
import com.nown.app.domain.model.OnboardingStep
import com.nown.app.domain.model.ProtectionStatus
import com.nown.app.testing.ComposeUiTest
import com.nown.app.testing.protectionStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class NownOnboardingScreenTest : ComposeUiTest() {
    private var completed = 0
    private var cancelledEnrollment = 0
    private var openedAccessibility = 0

    private fun showOnboarding(
        protection: ProtectionStatus = protectionStatus(),
        initialStep: OnboardingStep = OnboardingStep.INTRO,
        enrolling: Boolean = false,
    ) = setNownContent {
        NownOnboardingScreen(
            initialStep = initialStep,
            protection = protection,
            enrolling = enrolling,
            enrollmentMessage = null,
            onEnrollTag = {},
            onCancelEnrollment = { cancelledEnrollment++ },
            onOpenNfcSettings = {},
            onOpenAccessibilitySettings = { openedAccessibility++ },
            onOpenUsageAccessSettings = {},
            onComplete = { completed++ },
            onBackAtStart = {},
        )
    }

    private fun clickButton(textId: Int) = compose.onNodeWithText(str(textId)).performClick()

    private fun assertTitle(textId: Int) = compose.onNodeWithText(str(textId)).assertIsDisplayed()

    @Test
    fun `ready standard device walks through every step and finishes on app activity`() {
        showOnboarding()

        clickButton(R.string.onboarding_intro_action)
        assertTitle(R.string.onboarding_puck_title)
        clickButton(R.string.onboarding_continue)
        assertTitle(R.string.onboarding_guard_title)
        clickButton(R.string.onboarding_continue)
        assertTitle(R.string.onboarding_activity_title)
        assertEquals(0, completed)

        clickButton(R.string.onboarding_finish_action)
        assertEquals(1, completed)
    }

    @Test
    fun `back returns to the previous step`() {
        showOnboarding(initialStep = OnboardingStep.GUARD)

        compose.onNodeWithContentDescription(str(R.string.back_button)).performClick()

        assertTitle(R.string.onboarding_puck_title)
    }

    @Test
    fun `intro can be skipped`() {
        showOnboarding()

        clickButton(R.string.onboarding_skip)

        assertEquals(1, completed)
    }

    @Test
    fun `missing presence guard opens accessibility settings instead of continuing`() {
        showOnboarding(
            protection = protectionStatus(accessibilityEnabled = false),
            initialStep = OnboardingStep.GUARD,
        )

        clickButton(R.string.onboarding_guard_action)

        assertEquals(1, openedAccessibility)
        assertTitle(R.string.onboarding_guard_title)
    }

    @Test
    fun `active puck write disables the primary action and offers cancel`() {
        showOnboarding(
            protection = protectionStatus(hasPairedPuck = false),
            initialStep = OnboardingStep.PUCK,
            enrolling = true,
        )

        compose.onNodeWithText(str(R.string.onboarding_puck_waiting)).assertIsNotEnabled()
        clickButton(R.string.cancel_button)

        assertEquals(1, cancelledEnrollment)
    }

    @Test
    fun `hyperos step finishes only once both requirements are met`() {
        showOnboarding(
            protection = protectionStatus(requiresHyperOsSetup = true, hyperOsAutostartConfirmed = false),
            initialStep = OnboardingStep.HYPEROS,
        )

        assertTitle(R.string.onboarding_hyperos_title)
        compose.onNodeWithText(str(R.string.onboarding_finish_action)).assertIsNotEnabled()
    }

    @Test
    fun `first run on a hyperos device asks for reliability before the permissions`() {
        showOnboarding(protection = protectionStatus(requiresHyperOsSetup = true))

        clickButton(R.string.onboarding_intro_action)
        assertTitle(R.string.onboarding_puck_title)
        clickButton(R.string.onboarding_continue)
        assertTitle(R.string.onboarding_hyperos_title)
        clickButton(R.string.onboarding_continue)
        assertTitle(R.string.onboarding_guard_title)
        clickButton(R.string.onboarding_continue)
        assertTitle(R.string.onboarding_activity_title)
        assertEquals(0, completed)

        clickButton(R.string.onboarding_finish_action)
        assertEquals(1, completed)
    }

    @Test
    fun `hyperos setup from a start attempt finishes without repeating granted permissions`() {
        showOnboarding(
            protection = protectionStatus(requiresHyperOsSetup = true),
            initialStep = OnboardingStep.HYPEROS,
        )

        compose.onNodeWithText(str(R.string.onboarding_finish_action)).assertIsEnabled().performClick()

        assertEquals(1, completed)
    }

    @Test
    fun `hyperos setup from a start attempt continues with a missing permission`() {
        showOnboarding(
            protection = protectionStatus(requiresHyperOsSetup = true, accessibilityEnabled = false),
            initialStep = OnboardingStep.HYPEROS,
        )

        clickButton(R.string.onboarding_continue)

        assertTitle(R.string.onboarding_guard_title)
        assertEquals(0, completed)
    }

    @Test
    fun `guard setup from a start attempt finishes when app activity is already granted`() {
        showOnboarding(initialStep = OnboardingStep.GUARD)

        clickButton(R.string.onboarding_finish_action)

        assertEquals(1, completed)
    }

    @Test
    fun `hyperos target on a non xiaomi device opens the next step`() {
        showOnboarding(initialStep = OnboardingStep.HYPEROS)

        assertTitle(R.string.onboarding_guard_title)
    }

    @Test
    fun `first run without notifications ends with the optional notifications step`() {
        showOnboarding(
            protection = protectionStatus(notificationsAllowed = false),
            initialStep = OnboardingStep.INTRO,
        )

        clickButton(R.string.onboarding_intro_action)
        clickButton(R.string.onboarding_continue)
        clickButton(R.string.onboarding_continue)
        assertTitle(R.string.onboarding_activity_title)
        clickButton(R.string.onboarding_continue)

        assertTitle(R.string.onboarding_notifications_title)
        compose.onNodeWithText(str(R.string.onboarding_notifications_action)).assertIsEnabled()
        assertEquals(0, completed)

        clickButton(R.string.onboarding_not_now)
        assertEquals(1, completed)
    }

    @Test
    fun `allowed notifications skip the notifications step`() {
        showOnboarding(protection = protectionStatus(notificationsAllowed = true))

        clickButton(R.string.onboarding_intro_action)
        clickButton(R.string.onboarding_continue)
        clickButton(R.string.onboarding_continue)
        clickButton(R.string.onboarding_finish_action)

        assertEquals(1, completed)
        compose.onNodeWithText(str(R.string.onboarding_notifications_title)).assertDoesNotExist()
    }

    @Test
    fun `setup reached from a start attempt never asks for notifications`() {
        showOnboarding(
            protection = protectionStatus(notificationsAllowed = false),
            initialStep = OnboardingStep.ACTIVITY,
        )

        clickButton(R.string.onboarding_finish_action)

        assertEquals(1, completed)
    }
}
