package com.nown.app.device

import androidx.core.content.UnusedAppRestrictionsConstants
import com.nown.app.domain.model.UnusedAppRestrictionsState
import org.junit.Assert.assertEquals
import org.junit.Test

class UnusedAppRestrictionsMonitorTest {
    @Test
    fun `platform result is displayed without inferring a system exemption`() {
        val expected = mapOf(
            UnusedAppRestrictionsConstants.DISABLED to UnusedAppRestrictionsState.DISABLED,
            UnusedAppRestrictionsConstants.FEATURE_NOT_AVAILABLE to UnusedAppRestrictionsState.UNAVAILABLE,
            UnusedAppRestrictionsConstants.API_30_BACKPORT to UnusedAppRestrictionsState.ENABLED,
            UnusedAppRestrictionsConstants.API_30 to UnusedAppRestrictionsState.ENABLED,
            UnusedAppRestrictionsConstants.API_31 to UnusedAppRestrictionsState.ENABLED,
            UnusedAppRestrictionsConstants.ERROR to UnusedAppRestrictionsState.ERROR,
            -1 to UnusedAppRestrictionsState.ERROR,
            999 to UnusedAppRestrictionsState.ERROR,
        )
        expected.forEach { (platformStatus, state) ->
            assertEquals(state, UnusedAppRestrictionsMonitor.fromPlatformStatus(platformStatus))
        }
    }

    @Test
    fun `refresh invalidates a previously displayed disabled state`() {
        val replies = mutableListOf<(UnusedAppRestrictionsState) -> Unit>()
        val monitor = UnusedAppRestrictionsMonitor { done -> replies.add(done) }
        monitor.refresh()
        replies[0](UnusedAppRestrictionsState.DISABLED)
        assertEquals(UnusedAppRestrictionsState.DISABLED, monitor.state.value)
        monitor.refresh()
        assertEquals(UnusedAppRestrictionsState.CHECKING, monitor.state.value)
        replies[1](UnusedAppRestrictionsState.ENABLED)
        assertEquals(UnusedAppRestrictionsState.ENABLED, monitor.state.value)
    }

    @Test
    fun `an old response cannot overwrite a newer completed result`() {
        val replies = mutableListOf<(UnusedAppRestrictionsState) -> Unit>()
        val monitor = UnusedAppRestrictionsMonitor { done -> replies.add(done) }
        monitor.refresh()
        monitor.refresh()
        replies[1](UnusedAppRestrictionsState.ENABLED)
        assertEquals(UnusedAppRestrictionsState.ENABLED, monitor.state.value)
        replies[0](UnusedAppRestrictionsState.DISABLED)
        assertEquals(UnusedAppRestrictionsState.ENABLED, monitor.state.value)
    }

    @Test
    fun `an old response cannot complete a newer pending check`() {
        val replies = mutableListOf<(UnusedAppRestrictionsState) -> Unit>()
        val monitor = UnusedAppRestrictionsMonitor { done -> replies.add(done) }
        monitor.refresh()
        monitor.refresh()
        replies[0](UnusedAppRestrictionsState.DISABLED)
        assertEquals(UnusedAppRestrictionsState.CHECKING, monitor.state.value)
        replies[1](UnusedAppRestrictionsState.ERROR)
        assertEquals(UnusedAppRestrictionsState.ERROR, monitor.state.value)
    }

    @Test
    fun `a failed read shows error and retry can recover`() {
        var fail = true
        val monitor = UnusedAppRestrictionsMonitor { done ->
            if (fail) throw IllegalStateException("unavailable")
            done(UnusedAppRestrictionsState.DISABLED)
        }
        monitor.refresh()
        assertEquals(UnusedAppRestrictionsState.ERROR, monitor.state.value)
        fail = false
        monitor.refresh()
        assertEquals(UnusedAppRestrictionsState.DISABLED, monitor.state.value)
    }

    @Test
    fun `duplicate callbacks do not change an already completed result`() {
        var reply: ((UnusedAppRestrictionsState) -> Unit)? = null
        val monitor = UnusedAppRestrictionsMonitor { reply = it }
        monitor.refresh()
        val callback = checkNotNull(reply)
        callback(UnusedAppRestrictionsState.ENABLED)
        callback(UnusedAppRestrictionsState.DISABLED)
        assertEquals(UnusedAppRestrictionsState.ENABLED, monitor.state.value)
    }
}
