package com.nown.app.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import com.nown.app.domain.model.PendingUiAction
import com.nown.app.domain.usecase.StartSessionDestination
import com.nown.app.domain.usecase.onboardingScreen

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
 * Screen and onboarding position are saveable across Activity recreation.
 * Dialogs intentionally remain transient so an old confirmation is never
 * replayed after recreation or process restoration.
 */
class NownAppState(
    initialScreen: NownScreen,
    initialOnboardingScreen: Int = 0,
) {
    var screen by mutableStateOf(initialScreen)
        private set

    var dialog by mutableStateOf<NownDialog?>(null)
        private set

    var onboardingStartScreen by mutableIntStateOf(initialOnboardingScreen)
        private set

    fun routeStartDestination(destination: StartSessionDestination) {
        dialog = null
        when (destination) {
            StartSessionDestination.APP_PICKER -> screen = NownScreen.APP_PICKER
            StartSessionDestination.CONFIRM -> dialog = NownDialog.START_CONFIRM
            else -> destination.onboardingScreen()?.let { onboardingScreen ->
                onboardingStartScreen = onboardingScreen
                screen = NownScreen.ONBOARDING
            }
        }
    }

    fun consumePendingAction(
        action: PendingUiAction,
        sessionActive: Boolean,
        startDestination: StartSessionDestination,
    ) {
        when (action) {
            PendingUiAction.APP_PICKER -> screen = NownScreen.APP_PICKER

            PendingUiAction.START_CONFIRM -> {
                screen = NownScreen.DASHBOARD
                routeStartDestination(startDestination)
            }

            PendingUiAction.END_CONFIRM -> {
                if (sessionActive) {
                    screen = NownScreen.DASHBOARD
                    dialog = NownDialog.END_CONFIRM
                }
            }

            PendingUiAction.ONBOARDING_PUCK -> openOnboarding(1)
            PendingUiAction.ONBOARDING_GUARD -> openOnboarding(2)
            PendingUiAction.ONBOARDING_ACTIVITY -> openOnboarding(3)
            PendingUiAction.ONBOARDING_HYPEROS -> openOnboarding(4)
        }
    }

    fun onSessionActiveChanged(active: Boolean) {
        when {
            active && dialog == NownDialog.START_CONFIRM -> dialog = null
            !active && dialog == NownDialog.END_CONFIRM -> dialog = null
        }
    }

    fun dismissDialog() {
        dialog = null
    }

    fun openDashboard() {
        screen = NownScreen.DASHBOARD
    }

    fun openSettings() {
        screen = NownScreen.SETTINGS
    }

    fun openAppPicker() {
        screen = NownScreen.APP_PICKER
    }

    fun completeOnboarding() {
        onboardingStartScreen = 0
        screen = NownScreen.DASHBOARD
    }

    private fun openOnboarding(step: Int) {
        onboardingStartScreen = step
        screen = NownScreen.ONBOARDING
    }

    companion object {
        val Saver: Saver<NownAppState, List<String>> = Saver(
            save = { state ->
                listOf(
                    state.screen.name,
                    state.onboardingStartScreen.toString(),
                )
            },
            restore = { saved ->
                NownAppState(
                    initialScreen = runCatching { NownScreen.valueOf(saved[0]) }
                        .getOrDefault(NownScreen.DASHBOARD),
                    initialOnboardingScreen = saved.getOrNull(1)?.toIntOrNull() ?: 0,
                )
            },
        )
    }
}
