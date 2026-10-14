package com.nown.app.domain.model

enum class UnusedAppRestrictionsState {
    CHECKING,
    DISABLED,
    SYSTEM_EXEMPT,
    UNAVAILABLE,
    ENABLED,
    ERROR;

    val isReady: Boolean
        get() = this == DISABLED || this == SYSTEM_EXEMPT || this == UNAVAILABLE
}

