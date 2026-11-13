package com.nown.app.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import com.nown.app.domain.model.OnboardingStep
import com.nown.app.domain.model.PendingUiAction
import com.nown.app.domain.usecase.StartSessionDestination
import com.nown.app.domain.usecase.onboardingStep

enum class NownScreen {
    DASHBOARD,
    SETTINGS,
    APP_PICKER,
    ONBOARDING,
}

enum class NownDialog {
    START_CONFIRM,
    END_CONFIRM,
}

/**
 * Owns app-level navigation and transient dialog state.
 *
 * Screen and onboarding position survive Activity recreation. Confirmation
 * dialogs intentionally do not, so an old start/end confirmation is never
 * replayed after recreation or process restoration.
 */
class NownUiState(
    initialScreen: NownScreen,
    initialOnboardingStep: OnboardingStep = OnboardingStep.INTRO,
) {
    var screen by mutableStateOf(initialScreen)
        private set

    var dialog by mutableStateOf<NownDialog?>(null)
        private set

    var onboardingStartStep by mutableStateOf(initialOnboardingStep)
        private set

    fun routeStartDestination(destination: StartSessionDestination) {
        dialog = null
        when (destination) {
            StartSessionDestination.APP_PICKER -> screen = NownScreen.APP_PICKER
            StartSessionDestination.CONFIRM -> dialog = NownDialog.START_CONFIRM
            else -> destination.onboardingStep()?.let(::showOnboarding)
        }
    }

    fun consumePendingAction(
        action: PendingUiAction,
        sessionActive: Boolean,
        currentStartDestination: () -> StartSessionDestination,
    ) {
        when (action) {
            PendingUiAction.START -> {
                // NFC chooses a destination before the Activity starts. On a cold
                // launch that snapshot can be stale by the time UI consumes it.
                screen = NownScreen.DASHBOARD
                dialog = null
                if (!sessionActive) routeStartDestination(currentStartDestination())
            }

            PendingUiAction.END_CONFIRM -> {
                if (sessionActive) {
                    screen = NownScreen.DASHBOARD
                    dialog = NownDialog.END_CONFIRM
                }
            }
        }
    }

    fun reconcileDialogWithSession(sessionActive: Boolean) {
        when {
            sessionActive && dialog == NownDialog.START_CONFIRM -> dialog = null
            !sessionActive && dialog == NownDialog.END_CONFIRM -> dialog = null
        }
    }

    fun dismissDialog() {
        dialog = null
    }

    fun showDashboard() {
        screen = NownScreen.DASHBOARD
    }

    fun openSettings() {
        screen = NownScreen.SETTINGS
    }

    fun openAppPicker() {
        screen = NownScreen.APP_PICKER
    }

    fun finishOnboarding() {
        onboardingStartStep = OnboardingStep.INTRO
        screen = NownScreen.DASHBOARD
    }

    private fun showOnboarding(step: OnboardingStep) {
        onboardingStartStep = step
        screen = NownScreen.ONBOARDING
    }

    companion object {
        val Saver: Saver<NownUiState, List<String>> = Saver(
            save = { state ->
                listOf(
                    state.screen.name,
                    state.onboardingStartStep.name,
                )
            },
            restore = { saved ->
                NownUiState(
                    initialScreen = saved.firstOrNull()
                        ?.let { runCatching { NownScreen.valueOf(it) }.getOrNull() }
                        ?: NownScreen.DASHBOARD,
                    initialOnboardingStep = saved.getOrNull(1)
                        ?.let { runCatching { OnboardingStep.valueOf(it) }.getOrNull() }
                        ?: OnboardingStep.INTRO,
                )
            },
        )
    }
}
