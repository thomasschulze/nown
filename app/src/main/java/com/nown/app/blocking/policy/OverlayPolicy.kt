package com.nown.app.blocking.policy

/**
 * Pure decision rules of the blocking engine: given foreground signals and the
 * current overlay state, decide whether to block, start leaving, or do nothing.
 *
 * [com.nown.app.blocking.service.NownAccessibilityService] gathers the signals
 * (Accessibility, UsageStats), owns timing and executes the decisions (overlay,
 * Home action, exit confirmation delay). Keeping the rules here makes them unit
 * testable without Android.
 */
class OverlayPolicy(
    private val ownPackage: String,
    private val shouldBlock: (String) -> Boolean,
    private val homePackages: () -> Set<String>,
    val transientPackages: Set<String> = TRANSIENT_SYSTEM_PACKAGES,
) {
    /** Reaction to a single foreground signal from Accessibility or the usage poller. */
    sealed interface SignalDecision {
        /** Not relevant: no session, Nown is in front, own or transient package. */
        data object Ignore : SignalDecision

        /** A selected app is in front: remember it and show the overlay. */
        data class Block(val packageName: String) : SignalDecision

        /** Another app is in front: remember it and request leaving the overlay. */
        data class Leave(val packageName: String) : SignalDecision
    }

    fun onForegroundSignal(
        packageName: String,
        sessionActive: Boolean,
        nownUiVisible: Boolean,
    ): SignalDecision {
        if (!sessionActive) return SignalDecision.Ignore
        if (nownUiVisible) return SignalDecision.Ignore
        if (packageName.isBlank() || packageName == ownPackage) return SignalDecision.Ignore

        return when {
            shouldBlock(packageName) -> SignalDecision.Block(packageName)
            packageName in homePackages() -> SignalDecision.Leave(packageName)
            packageName !in transientPackages -> SignalDecision.Leave(packageName)
            else -> SignalDecision.Ignore
        }
    }

    /**
     * Foreground candidate for a monitor tick: a usable fresh detection wins,
     * otherwise the last known foreground package is kept. The service stores
     * the result as its new last foreground package.
     */
    fun foregroundCandidate(detected: String?, lastForeground: String?): String? =
        if (detected != null && detected != ownPackage && detected !in transientPackages) {
            detected
        } else {
            lastForeground
        }

    /** Reaction of a periodic monitor tick to the current foreground candidate. */
    sealed interface TickDecision {
        data object None : TickDecision

        /** The candidate is a selected app: keep or show the overlay. */
        data class Block(val packageName: String) : TickDecision

        /** The overlay is showing over a non-selected app: request leaving. */
        data class Leave(val packageName: String) : TickDecision
    }

    fun onMonitorTick(candidate: String?, overlayShowing: Boolean): TickDecision = when {
        candidate != null && shouldBlock(candidate) -> TickDecision.Block(candidate)
        overlayShowing && candidate != null && candidate != ownPackage -> TickDecision.Leave(candidate)
        else -> TickDecision.None
    }

    /** How to handle a request to leave the overlay for [packageName]. */
    sealed interface ExitRequest {
        /** Nothing to do: no overlay, or the package cannot justify leaving. */
        data object Ignore : ExitRequest

        /** The package is blocked after all: drop any pending exit. */
        data object CancelPending : ExitRequest

        /** Start (or restart) the short confirmation delay for this package. */
        data class Schedule(val packageName: String) : ExitRequest
    }

    fun onExitRequested(packageName: String, overlayShowing: Boolean, pendingPackage: String?): ExitRequest {
        if (!overlayShowing) return ExitRequest.Ignore
        if (packageName.isBlank() || packageName == ownPackage || packageName in transientPackages) {
            return ExitRequest.Ignore
        }
        if (shouldBlock(packageName)) return ExitRequest.CancelPending
        // Window transitions can arrive out of order (especially launcher -> app).
        // A repeated request for the same package keeps the running delay.
        if (pendingPackage == packageName) return ExitRequest.Ignore
        return ExitRequest.Schedule(packageName)
    }

    /** Outcome once the exit confirmation delay has elapsed. */
    sealed interface ExitConfirmation {
        /** No trustworthy foreground package: leave the overlay as it is. */
        data object Keep : ExitConfirmation

        /** A selected app is in front after all: remember it and show the overlay. */
        data class Block(val packageName: String) : ExitConfirmation

        /** A non-selected app is in front: remember it and hide the overlay. */
        data class Hide(val packageName: String) : ExitConfirmation
    }

    /**
     * While the overlay is visible, Accessibility can still inspect the app window
     * beneath it. Prefer that over the usage history, and both over the package the
     * exit was requested for. The sources are queried lazily in that order.
     */
    fun confirmExit(
        windowPackage: () -> String?,
        usagePackage: () -> String?,
        expectedPackage: String?,
    ): ExitConfirmation {
        val confirmed = windowPackage()
            ?: usagePackage()?.takeIf { it != ownPackage }
            ?: expectedPackage

        if (confirmed.isNullOrBlank() || confirmed in transientPackages) return ExitConfirmation.Keep
        if (shouldBlock(confirmed)) return ExitConfirmation.Block(confirmed)
        return ExitConfirmation.Hide(confirmed)
    }

    companion object {
        val TRANSIENT_SYSTEM_PACKAGES = setOf(
            "android",
            "com.android.systemui",
            "com.google.android.inputmethod.latin",
            "com.android.inputmethod.latin",
            "com.samsung.android.honeyboard",
            "com.swiftkey.languageprovider",
            "com.touchtype.swiftkey",
        )
    }
}
