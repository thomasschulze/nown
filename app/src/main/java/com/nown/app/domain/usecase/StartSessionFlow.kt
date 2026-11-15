// Named for the flow (destination enum plus routing functions), not for the enum.
@file:Suppress("ktlint:standard:filename")

package com.nown.app.domain.usecase

import com.nown.app.domain.model.OnboardingStep

enum class StartSessionDestination {
    APP_PICKER,
    ONBOARDING_PUCK,
    ONBOARDING_GUARD,
    ONBOARDING_ACTIVITY,
    ONBOARDING_HYPEROS,
    CONFIRM,
}

fun resolveStartSessionDestination(
    hasSelectedApps: Boolean,
    accessibilityEnabled: Boolean,
    usageAccessGranted: Boolean,
    nfcReady: Boolean,
    hyperosReady: Boolean = true,
): StartSessionDestination = when {
    !hasSelectedApps -> StartSessionDestination.APP_PICKER

    !nfcReady -> StartSessionDestination.ONBOARDING_PUCK

    // Same order as the onboarding steps: HyperOS reliability comes before the
    // permissions it keeps alive.
    !hyperosReady -> StartSessionDestination.ONBOARDING_HYPEROS

    !accessibilityEnabled -> StartSessionDestination.ONBOARDING_GUARD

    !usageAccessGranted -> StartSessionDestination.ONBOARDING_ACTIVITY

    else -> StartSessionDestination.CONFIRM
}

/** The onboarding step a start request is routed to, or null outside onboarding. */
fun StartSessionDestination.onboardingStep(): OnboardingStep? = when (this) {
    StartSessionDestination.ONBOARDING_PUCK -> OnboardingStep.PUCK

    StartSessionDestination.ONBOARDING_GUARD -> OnboardingStep.GUARD

    StartSessionDestination.ONBOARDING_ACTIVITY -> OnboardingStep.ACTIVITY

    StartSessionDestination.ONBOARDING_HYPEROS -> OnboardingStep.HYPEROS

    StartSessionDestination.APP_PICKER,
    StartSessionDestination.CONFIRM,
    -> null
}
