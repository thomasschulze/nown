package com.nown.app.nfc

import com.nown.app.domain.model.PendingUiAction
import com.nown.app.domain.usecase.StartSessionDestination

data class PuckTapped(
    val recognized: Boolean,
)

sealed interface PuckTapResult {
    data object InvalidPuck : PuckTapResult

    /** Brings Nown to the front without navigating, like tapping the app icon. */
    data object OpenSetup : PuckTapResult

    data class OpenUi(
        val action: PendingUiAction,
        val acknowledge: Boolean,
    ) : PuckTapResult
}

/**
 * Central decision point for a physical puck tap.
 *
 * Android NFC dispatch, duplicate suppression and vibration stay in the Activity;
 * this handler owns only the semantic decision about what the tap means.
 */
class PuckTapHandler(
    private val isSessionActive: () -> Boolean,
    private val isOnboardingCompleted: () -> Boolean,
    private val currentStartDestination: () -> StartSessionDestination,
) {
    fun handle(action: PuckTapped): PuckTapResult {
        if (!action.recognized) return PuckTapResult.InvalidPuck

        if (isSessionActive()) {
            return PuckTapResult.OpenUi(
                action = PendingUiAction.END_CONFIRM,
                acknowledge = true,
            )
        }

        // During first-run setup a start request would pull the user out of the
        // current step (e.g. into the app picker while granting a permission).
        // The tap only brings Nown back to where the user left it.
        if (!isOnboardingCompleted()) return PuckTapResult.OpenSetup

        // Vibrate only when the tap leads straight to the start confirmation;
        // a tap that routes to setup is not yet a successful start request.
        return PuckTapResult.OpenUi(
            action = PendingUiAction.START,
            acknowledge = currentStartDestination() == StartSessionDestination.CONFIRM,
        )
    }
}
