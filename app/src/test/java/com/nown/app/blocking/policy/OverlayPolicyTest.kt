package com.nown.app.blocking.policy

import com.nown.app.blocking.policy.OverlayPolicy.ExitConfirmation
import com.nown.app.blocking.policy.OverlayPolicy.ExitRequest
import com.nown.app.blocking.policy.OverlayPolicy.SignalDecision
import com.nown.app.blocking.policy.OverlayPolicy.TickDecision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Characterization tests: they pin the blocking engine's decisions as they were
 * when the rules were extracted from NownAccessibilityService. A failing test
 * means a behaviour change that needs a device regression run.
 */
class OverlayPolicyTest {
    private val own = "com.nown.app"
    private val blocked = "com.social.app"
    private val other = "com.calculator.app"
    private val launcher = "com.launcher"
    private val systemUi = "com.android.systemui"

    private var homeQueries = 0
    private val policy = OverlayPolicy(
        ownPackage = own,
        shouldBlock = { it == blocked },
        homePackages = {
            homeQueries++
            setOf(launcher)
        },
    )

    // --- Foreground signals -------------------------------------------------

    private fun signal(pkg: String, sessionActive: Boolean = true, nownUiVisible: Boolean = false) =
        policy.onForegroundSignal(pkg, sessionActive, nownUiVisible)

    @Test
    fun `blocked app in front is blocked`() {
        assertEquals(SignalDecision.Block(blocked), signal(blocked))
    }

    @Test
    fun `launcher and other apps request leaving`() {
        assertEquals(SignalDecision.Leave(launcher), signal(launcher))
        assertEquals(SignalDecision.Leave(other), signal(other))
    }

    @Test
    fun `transient system packages are ignored`() {
        assertEquals(SignalDecision.Ignore, signal(systemUi))
        assertEquals(SignalDecision.Ignore, signal("android"))
    }

    @Test
    fun `a home package wins over the transient list`() {
        val policyWithSystemHome = OverlayPolicy(own, { false }, { setOf(systemUi) })
        assertEquals(
            SignalDecision.Leave(systemUi),
            policyWithSystemHome.onForegroundSignal(systemUi, sessionActive = true, nownUiVisible = false),
        )
    }

    @Test
    fun `nothing happens without a session, while Nown is visible, or for own and blank packages`() {
        assertEquals(SignalDecision.Ignore, signal(blocked, sessionActive = false))
        assertEquals(SignalDecision.Ignore, signal(blocked, nownUiVisible = true))
        assertEquals(SignalDecision.Ignore, signal(own))
        assertEquals(SignalDecision.Ignore, signal(""))
    }

    @Test
    fun `home packages are only resolved when the app is not blocked`() {
        signal(blocked)
        assertEquals(0, homeQueries)
        signal(other)
        assertEquals(1, homeQueries)
    }

    // --- Monitor ticks --------------------------------------------------------

    @Test
    fun `a usable detection replaces the last foreground package`() {
        assertEquals(other, policy.foregroundCandidate(detected = other, lastForeground = blocked))
    }

    @Test
    fun `own, transient or missing detections keep the last foreground package`() {
        assertEquals(blocked, policy.foregroundCandidate(detected = own, lastForeground = blocked))
        assertEquals(blocked, policy.foregroundCandidate(detected = systemUi, lastForeground = blocked))
        assertEquals(blocked, policy.foregroundCandidate(detected = null, lastForeground = blocked))
        assertNull(policy.foregroundCandidate(detected = null, lastForeground = null))
    }

    @Test
    fun `tick blocks a blocked candidate whether or not the overlay is showing`() {
        assertEquals(TickDecision.Block(blocked), policy.onMonitorTick(blocked, overlayShowing = false))
        assertEquals(TickDecision.Block(blocked), policy.onMonitorTick(blocked, overlayShowing = true))
    }

    @Test
    fun `tick requests leaving only while the overlay is showing`() {
        assertEquals(TickDecision.Leave(other), policy.onMonitorTick(other, overlayShowing = true))
        assertEquals(TickDecision.None, policy.onMonitorTick(other, overlayShowing = false))
        assertEquals(TickDecision.None, policy.onMonitorTick(null, overlayShowing = true))
        assertEquals(TickDecision.None, policy.onMonitorTick(own, overlayShowing = true))
    }

    // --- Exit requests --------------------------------------------------------

    @Test
    fun `exit is scheduled for a non-blocked app while the overlay is showing`() {
        assertEquals(
            ExitRequest.Schedule(other),
            policy.onExitRequested(other, overlayShowing = true, pendingPackage = null),
        )
    }

    @Test
    fun `a pending exit for another package is rescheduled, the same package keeps its delay`() {
        assertEquals(
            ExitRequest.Schedule(other),
            policy.onExitRequested(other, overlayShowing = true, pendingPackage = launcher),
        )
        assertEquals(ExitRequest.Ignore, policy.onExitRequested(other, overlayShowing = true, pendingPackage = other))
    }

    @Test
    fun `a blocked app cancels a pending exit`() {
        assertEquals(
            ExitRequest.CancelPending,
            policy.onExitRequested(blocked, overlayShowing = true, pendingPackage = other),
        )
    }

    @Test
    fun `exit requests are ignored without overlay or for own, blank and transient packages`() {
        assertEquals(ExitRequest.Ignore, policy.onExitRequested(other, overlayShowing = false, pendingPackage = null))
        assertEquals(ExitRequest.Ignore, policy.onExitRequested(blocked, overlayShowing = false, pendingPackage = null))
        assertEquals(ExitRequest.Ignore, policy.onExitRequested(own, overlayShowing = true, pendingPackage = null))
        assertEquals(ExitRequest.Ignore, policy.onExitRequested("", overlayShowing = true, pendingPackage = null))
        assertEquals(ExitRequest.Ignore, policy.onExitRequested(systemUi, overlayShowing = true, pendingPackage = null))
    }

    // --- Exit confirmation ----------------------------------------------------

    @Test
    fun `window beneath the overlay wins and usage is then not queried`() {
        var usageQueried = false
        val result = policy.confirmExit(
            windowPackage = { other },
            usagePackage = {
                usageQueried = true
                blocked
            },
            expectedPackage = launcher,
        )
        assertEquals(ExitConfirmation.Hide(other), result)
        assertEquals(false, usageQueried)
    }

    @Test
    fun `usage history is used when no window is found, ignoring Nown itself`() {
        assertEquals(
            ExitConfirmation.Hide(launcher),
            policy.confirmExit(windowPackage = { null }, usagePackage = { launcher }, expectedPackage = other),
        )
        assertEquals(
            ExitConfirmation.Hide(other),
            policy.confirmExit(windowPackage = { null }, usagePackage = { own }, expectedPackage = other),
        )
    }

    @Test
    fun `the requested package is the last fallback`() {
        assertEquals(
            ExitConfirmation.Hide(other),
            policy.confirmExit(windowPackage = { null }, usagePackage = { null }, expectedPackage = other),
        )
    }

    @Test
    fun `a blocked app found during confirmation keeps blocking`() {
        assertEquals(
            ExitConfirmation.Block(blocked),
            policy.confirmExit(windowPackage = { blocked }, usagePackage = { null }, expectedPackage = other),
        )
    }

    @Test
    fun `no trustworthy package keeps the overlay`() {
        assertEquals(
            ExitConfirmation.Keep,
            policy.confirmExit(windowPackage = { null }, usagePackage = { null }, expectedPackage = null),
        )
        assertEquals(
            ExitConfirmation.Keep,
            policy.confirmExit(windowPackage = { systemUi }, usagePackage = { null }, expectedPackage = other),
        )
        assertEquals(
            ExitConfirmation.Keep,
            policy.confirmExit(windowPackage = { "" }, usagePackage = { null }, expectedPackage = other),
        )
    }
}
