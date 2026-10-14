package com.nown.app.domain.model

enum class UnusedAppRestrictionsState {
    CHECKING,
    DISABLED,
    UNAVAILABLE,
    ENABLED,
    ERROR;

    val isReady: Boolean
        get() = this == DISABLED || this == UNAVAILABLE
}

