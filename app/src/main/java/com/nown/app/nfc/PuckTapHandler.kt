package com.nown.app.nfc

import com.nown.app.domain.model.PendingUiAction
import com.nown.app.domain.usecase.StartSessionDestination
import com.nown.app.domain.usecase.pendingUiAction

data class PuckTapped(
    val recognized: Boolean,
)

sealed interface PuckTapResult {
    data object InvalidPuck : PuckTapResult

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

        val destination = currentStartDestination()
        return PuckTapResult.OpenUi(
            action = destination.pendingUiAction(),
            acknowledge = destination == StartSessionDestination.CONFIRM,
        )
    }
}
