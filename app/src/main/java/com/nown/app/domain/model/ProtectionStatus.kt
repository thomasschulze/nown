package com.nown.app.domain.model

/**
 * Snapshot of everything that keeps a focus session reliable: detection
 * permissions, NFC and the HyperOS background requirements.
 *
 * This is the single place for the readiness rules. Start routing, dashboard,
 * Settings, onboarding, the active-session warning and the foreground-service
 * notification all derive their state from it instead of combining the raw
 * flags themselves. Read it through `ProtectionStatusReader`.
 */
data class ProtectionStatus(
    val accessibilityEnabled: Boolean,
    val usageAccessGranted: Boolean,
    val nfcAvailable: Boolean,
    val nfcEnabled: Boolean,
    val hasPairedPuck: Boolean,
    /** Xiaomi / Redmi / POCO: HyperOS needs the two background requirements below. */
    val requiresHyperOsSetup: Boolean,
    val batteryUnrestricted: Boolean,
    /** User confirmation; HyperOS has no public read API for background autostart. */
    val hyperOsAutostartConfirmed: Boolean,
    /**
     * Whether Nown may post notifications (Android 13+ permission, or the app's
     * notification switch). Optional: without it the session still runs, only
     * the session notification and its warnings stay hidden. It is deliberately
     * not part of any readiness rule or [sessionWarning].
     */
    val notificationsAllowed: Boolean,
) {
    /** Accessibility and Usage Access, both needed to detect a paused app. */
    val detectionReady: Boolean get() = accessibilityEnabled && usageAccessGranted

    /** Always true off HyperOS; on HyperOS both background requirements are met. */
    val hyperOsReady: Boolean
        get() = !requiresHyperOsSetup || (batteryUnrestricted && hyperOsAutostartConfirmed)

    /** A paired puck can be read right now. */
    val puckReady: Boolean get() = nfcEnabled && hasPairedPuck

    /** Everything besides the puck that the dashboard summarizes as "permissions". */
    val permissionsReady: Boolean get() = detectionReady && hyperOsReady

    /**
     * This status for a start request that a recognized puck tap triggered.
     * Reading the paired puck proves NFC is on and the pairing exists for that
     * one request, even if the status was read before Android reported NFC on.
     */
    fun afterPuckTap(): ProtectionStatus = copy(nfcAvailable = true, nfcEnabled = true, hasPairedPuck = true)

    /**
     * The single most important reason why protection is degraded during a
     * session, or null. Ordered by priority: detection permissions first, then
     * NFC, then HyperOS background restrictions. A device without NFC hardware
     * never gets the NFC warning.
     */
    val sessionWarning: SessionWarning?
        get() = when {
            !accessibilityEnabled -> SessionWarning.ACCESSIBILITY
            !usageAccessGranted -> SessionWarning.USAGE_ACCESS
            nfcAvailable && !nfcEnabled -> SessionWarning.NFC_DISABLED
            requiresHyperOsSetup && !batteryUnrestricted -> SessionWarning.HYPEROS_BATTERY
            requiresHyperOsSetup && !hyperOsAutostartConfirmed -> SessionWarning.HYPEROS_AUTOSTART
            else -> null
        }
}

/** See [ProtectionStatus.sessionWarning]. */
enum class SessionWarning {
    ACCESSIBILITY,
    USAGE_ACCESS,
    NFC_DISABLED,
    HYPEROS_BATTERY,
    HYPEROS_AUTOSTART,
}
