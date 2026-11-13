package com.nown.app.testing

import com.nown.app.domain.model.ProtectionStatus

/** A fully protected device unless a test switches individual inputs off. */
fun protectionStatus(
    accessibilityEnabled: Boolean = true,
    usageAccessGranted: Boolean = true,
    nfcAvailable: Boolean = true,
    nfcEnabled: Boolean = true,
    hasPairedPuck: Boolean = true,
    requiresHyperOsSetup: Boolean = false,
    batteryUnrestricted: Boolean = true,
    hyperOsAutostartConfirmed: Boolean = true,
    notificationsAllowed: Boolean = true,
) = ProtectionStatus(
    accessibilityEnabled = accessibilityEnabled,
    usageAccessGranted = usageAccessGranted,
    nfcAvailable = nfcAvailable,
    nfcEnabled = nfcEnabled,
    hasPairedPuck = hasPairedPuck,
    requiresHyperOsSetup = requiresHyperOsSetup,
    batteryUnrestricted = batteryUnrestricted,
    hyperOsAutostartConfirmed = hyperOsAutostartConfirmed,
    notificationsAllowed = notificationsAllowed,
)
