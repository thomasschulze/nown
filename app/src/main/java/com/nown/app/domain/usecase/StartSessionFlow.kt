package com.nown.app.domain.usecase

import com.nown.app.domain.model.PendingUiAction

enum class StartSessionDestination {
    APP_PICKER,
    ONBOARDING_PUCK,
    ONBOARDING_GUARD,
    ONBOARDING_ACTIVITY,
    ONBOARDING_HYPEROS,
    ONBOARDING_UNUSED_APPS,
    CONFIRM,
}

fun resolveStartSessionDestination(
    hasSelectedApps: Boolean,
    accessibilityEnabled: Boolean,
    usageAccessGranted: Boolean,
    nfcReady: Boolean,
    hyperosReady: Boolean = true,
    unusedAppRestrictionsReady: Boolean = true,
): StartSessionDestination = when {
    !hasSelectedApps -> StartSessionDestination.APP_PICKER
    !nfcReady -> StartSessionDestination.ONBOARDING_PUCK
    !accessibilityEnabled -> StartSessionDestination.ONBOARDING_GUARD
    !usageAccessGranted -> StartSessionDestination.ONBOARDING_ACTIVITY
    !hyperosReady -> StartSessionDestination.ONBOARDING_HYPEROS
    !unusedAppRestrictionsReady -> StartSessionDestination.ONBOARDING_UNUSED_APPS
    else -> StartSessionDestination.CONFIRM
}

fun StartSessionDestination.onboardingScreen(): Int? = when (this) {
    StartSessionDestination.ONBOARDING_PUCK -> 1
    StartSessionDestination.ONBOARDING_GUARD -> 2
    StartSessionDestination.ONBOARDING_ACTIVITY -> 3
    StartSessionDestination.ONBOARDING_HYPEROS -> 4
    StartSessionDestination.ONBOARDING_UNUSED_APPS -> 5
    else -> null
}

fun StartSessionDestination.pendingUiAction(): PendingUiAction = when (this) {
    StartSessionDestination.APP_PICKER -> PendingUiAction.APP_PICKER
    StartSessionDestination.ONBOARDING_PUCK -> PendingUiAction.ONBOARDING_PUCK
    StartSessionDestination.ONBOARDING_GUARD -> PendingUiAction.ONBOARDING_GUARD
    StartSessionDestination.ONBOARDING_ACTIVITY -> PendingUiAction.ONBOARDING_ACTIVITY
    StartSessionDestination.ONBOARDING_HYPEROS -> PendingUiAction.ONBOARDING_HYPEROS
    StartSessionDestination.ONBOARDING_UNUSED_APPS -> PendingUiAction.ONBOARDING_UNUSED_APPS
    StartSessionDestination.CONFIRM -> PendingUiAction.START_CONFIRM
}
