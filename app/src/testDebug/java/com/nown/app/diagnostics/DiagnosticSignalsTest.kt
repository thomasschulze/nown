package com.nown.app.diagnostics

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticSignalsTest {
    @Test
    fun `first missing signal is observable but repeated polls are suppressed`() {
        val signals = DiagnosticSignals()
        assertTrue(signals.changed("accessibility.window", null))
        assertFalse(signals.changed("accessibility.window", null))
    }

    @Test
    fun `package transitions and loss remain observable`() {
        val signals = DiagnosticSignals()
        assertTrue(signals.changed("usage.foreground", "selected.app"))
        assertFalse(signals.changed("usage.foreground", "selected.app"))
        assertTrue(signals.changed("usage.foreground", "allowed.app"))
        assertTrue(signals.changed("usage.foreground", null))
        assertTrue(signals.changed("usage.foreground", "selected.app"))
    }

    @Test
    fun `independent sources do not suppress each other`() {
        val signals = DiagnosticSignals()
        assertTrue(signals.changed("accessibility.event", "selected.app"))
        assertTrue(signals.changed("accessibility.window", "selected.app"))
        assertTrue(signals.changed("usage.foreground", "selected.app"))
        assertFalse(signals.changed("accessibility.event", "selected.app"))
    }
}
