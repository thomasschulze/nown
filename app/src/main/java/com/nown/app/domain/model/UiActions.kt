package com.nown.app.domain.model

/** One persisted one-shot request from external entry points (currently NFC) into Nown's UI. */
enum class PendingUiAction {
    APP_PICKER,
    START_CONFIRM,
    END_CONFIRM,
    ONBOARDING_PUCK,
    ONBOARDING_GUARD,
    ONBOARDING_ACTIVITY,
    ONBOARDING_HYPEROS,
}
