// Named for the flow (destination enum plus routing functions), not for the enum.
@file:Suppress("ktlint:standard:filename")

package com.nown.app.domain.usecase

import com.nown.app.domain.model.OnboardingStep
import com.nown.app.domain.model.ProtectionStatus

enum class StartSessionDestination {
    APP_PICKER,
    ONBOARDING_PUCK,
    ONBOARDING_GUARD,
    ONBOARDING_ACTIVITY,
    ONBOARDING_HYPEROS,
    CONFIRM,
}

/**
 * Where a start request goes: the first missing requirement, in onboarding
 * order, or the confirmation. Readiness comes from [protection] only
 * (CLAUDE.md hard rule 5); for a puck tap pass [ProtectionStatus.afterPuckTap].
 */
fun resolveStartSessionDestination(hasSelectedApps: Boolean, protection: ProtectionStatus): StartSessionDestination =
    when {
        !hasSelectedApps -> StartSessionDestination.APP_PICKER

        !protection.puckReady -> StartSessionDestination.ONBOARDING_PUCK

        // Same order as the onboarding steps: HyperOS reliability comes before the
        // permissions it keeps alive.
        !protection.hyperOsReady -> StartSessionDestination.ONBOARDING_HYPEROS

        !protection.accessibilityEnabled -> StartSessionDestination.ONBOARDING_GUARD

        !protection.usageAccessGranted -> StartSessionDestination.ONBOARDING_ACTIVITY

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
