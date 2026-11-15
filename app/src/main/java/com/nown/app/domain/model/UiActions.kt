// Named for the concept, not for its single enum.
@file:Suppress("ktlint:standard:filename")

package com.nown.app.domain.model

/**
 * One-shot request from an external entry point (currently a puck tap) into
 * Nown's UI. It travels as an Intent extra and is never persisted, so a stale
 * request cannot replay after process death.
 */
enum class PendingUiAction {
    /**
     * The user wants to start a session. The UI re-resolves the start
     * destination when it consumes the request, because the state seen by the
     * NFC dispatch can be stale on a cold launch.
     */
    START,

    /** The user wants to end the active session: show the end confirmation. */
    END_CONFIRM,
}
