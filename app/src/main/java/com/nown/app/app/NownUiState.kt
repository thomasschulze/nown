package com.nown.app.app

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.listSaver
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

@Stable
class NownUiState(
    initialScreen: NownScreen,
    initialOnboardingStartScreen: Int = 0,
) {
    var screen by mutableStateOf(initialScreen)
        private set

    var dialog by mutableStateOf<NownDialog?>(null)
        private set

    var onboardingStartScreen by mutableStateOf(initialOnboardingStartScreen)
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
        currentStartDestination: () -> StartSessionDestination,
    ) {
        when (action) {
            PendingUiAction.APP_PICKER -> screen = NownScreen.APP_PICKER
            PendingUiAction.START_CONFIRM -> {
                screen = NownScreen.DASHBOARD
                routeStartDestination(currentStartDestination())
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

    fun reconcileDialogWithSession(sessionActive: Boolean) {
        when {
            sessionActive && dialog == NownDialog.START_CONFIRM -> dialog = null
            !sessionActive && dialog == NownDialog.END_CONFIRM -> dialog = null
        }
    }

    fun openSettings() {
        screen = NownScreen.SETTINGS
    }

    fun openAppPicker() {
        screen = NownScreen.APP_PICKER
    }

    fun showDashboard() {
        screen = NownScreen.DASHBOARD
    }

    fun finishOnboarding() {
        onboardingStartScreen = 0
        screen = NownScreen.DASHBOARD
    }

    fun dismissDialog() {
        dialog = null
    }

    private fun openOnboarding(startScreen: Int) {
        onboardingStartScreen = startScreen
        screen = NownScreen.ONBOARDING
    }

    companion object {
        val Saver = listSaver<NownUiState, Any>(
            save = { state ->
                listOf(
                    state.screen.name,
                    state.onboardingStartScreen,
                )
            },
            restore = { saved ->
                NownUiState(
                    initialScreen = NownScreen.valueOf(saved[0] as String),
                    initialOnboardingStartScreen = saved[1] as Int,
                )
            },
        )
    }
}
