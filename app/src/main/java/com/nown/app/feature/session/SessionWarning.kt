package com.nown.app.feature.session

/**
 * The single most important reason why protection is degraded during a session.
 * Ordered by priority: detection permissions first, then NFC, then HyperOS
 * background restrictions.
 */
enum class SessionWarning {
    ACCESSIBILITY,
    USAGE_ACCESS,
    NFC_DISABLED,
    HYPEROS_BATTERY,
    HYPEROS_AUTOSTART,
}

fun sessionWarning(
    accessibilityEnabled: Boolean,
    usageAccessGranted: Boolean,
    nfcAvailable: Boolean,
    nfcEnabled: Boolean,
    isXiaomiFamily: Boolean,
    isIgnoringBattery: Boolean,
    hyperOsAutostartConfirmed: Boolean,
): SessionWarning? = when {
    !accessibilityEnabled -> SessionWarning.ACCESSIBILITY
    !usageAccessGranted -> SessionWarning.USAGE_ACCESS
    nfcAvailable && !nfcEnabled -> SessionWarning.NFC_DISABLED
    isXiaomiFamily && !isIgnoringBattery -> SessionWarning.HYPEROS_BATTERY
    isXiaomiFamily && !hyperOsAutostartConfirmed -> SessionWarning.HYPEROS_AUTOSTART
    else -> null
}
