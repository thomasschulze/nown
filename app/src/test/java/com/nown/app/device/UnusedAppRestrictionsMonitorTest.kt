package com.nown.app.device

import androidx.core.content.UnusedAppRestrictionsConstants
import com.nown.app.domain.model.UnusedAppRestrictionsState
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UnusedAppRestrictionsMonitorTest {
    @Test
    fun `only disabled or unavailable restrictions are ready`() {
        assertTrue(UnusedAppRestrictionsMonitor.fromPlatformStatus(UnusedAppRestrictionsConstants.DISABLED).isReady)
        assertTrue(UnusedAppRestrictionsMonitor.fromPlatformStatus(UnusedAppRestrictionsConstants.FEATURE_NOT_AVAILABLE).isReady)
        for (value in listOf(
            UnusedAppRestrictionsConstants.API_30_BACKPORT,
            UnusedAppRestrictionsConstants.API_30,
            UnusedAppRestrictionsConstants.API_31,
        )) {
            assertEquals(UnusedAppRestrictionsState.ENABLED, UnusedAppRestrictionsMonitor.fromPlatformStatus(value))
        }
        for (value in listOf(UnusedAppRestrictionsConstants.ERROR, -1, 999)) {
            assertEquals(UnusedAppRestrictionsState.ERROR, UnusedAppRestrictionsMonitor.fromPlatformStatus(value))
        }
        assertFalse(UnusedAppRestrictionsState.CHECKING.isReady)
        assertFalse(UnusedAppRestrictionsState.ENABLED.isReady)
        assertFalse(UnusedAppRestrictionsState.ERROR.isReady)
    }

    @Test
    fun `resume check immediately invalidates previously ready state`() {
        val replies = mutableListOf<(UnusedAppRestrictionsState) -> Unit>()
        val monitor = UnusedAppRestrictionsMonitor { done -> replies.add(done) }
        monitor.refresh()
        replies[0](UnusedAppRestrictionsState.DISABLED)
        assertTrue(monitor.state.value.isReady)
        monitor.refresh()
        assertEquals(UnusedAppRestrictionsState.CHECKING, monitor.state.value)
        assertFalse(monitor.state.value.isReady)
        replies[1](UnusedAppRestrictionsState.ENABLED)
        assertFalse(monitor.state.value.isReady)
    }

    @Test
    fun `older response cannot restore readiness during a newer check`() = runBlocking {
        val replies = mutableListOf<(UnusedAppRestrictionsState) -> Unit>()
        val monitor = UnusedAppRestrictionsMonitor { done -> replies.add(done) }
        var resolved: UnusedAppRestrictionsState? = null
        val request = launch(start = CoroutineStart.UNDISPATCHED) {
            resolved = monitor.freshState()
        }
        monitor.refresh()
        replies[0](UnusedAppRestrictionsState.DISABLED)
        assertEquals(UnusedAppRestrictionsState.CHECKING, monitor.state.value)
        assertNull(resolved)
        replies[1](UnusedAppRestrictionsState.ENABLED)
        request.join()
        assertEquals(UnusedAppRestrictionsState.ENABLED, resolved)
        assertFalse(monitor.state.value.isReady)
    }

    @Test
    fun `newer result releases a start even if the superseded query never replies`() = runBlocking {
        val replies = mutableListOf<(UnusedAppRestrictionsState) -> Unit>()
        val monitor = UnusedAppRestrictionsMonitor { done -> replies.add(done) }
        var resolved: UnusedAppRestrictionsState? = null
        val request = launch(start = CoroutineStart.UNDISPATCHED) {
            resolved = monitor.freshState()
        }
        try {
            monitor.refresh()
            replies[1](UnusedAppRestrictionsState.ENABLED)
            yield()
            assertEquals(UnusedAppRestrictionsState.ENABLED, resolved)
            assertTrue(request.isCompleted)

            // A late ready response from the superseded query must still be ignored.
            replies[0](UnusedAppRestrictionsState.DISABLED)
            assertEquals(UnusedAppRestrictionsState.ENABLED, monitor.state.value)
        } finally {
            request.cancel()
        }
    }

    @Test
    fun `ready result queued before resume cannot bypass a newer pending check`() = runBlocking {
        val replies = mutableListOf<(UnusedAppRestrictionsState) -> Unit>()
        val monitor = UnusedAppRestrictionsMonitor { done -> replies.add(done) }
        var resolved: UnusedAppRestrictionsState? = null
        val request = launch(start = CoroutineStart.UNDISPATCHED) {
            resolved = monitor.freshState()
        }
        try {
            replies[0](UnusedAppRestrictionsState.DISABLED)
            // Reproduce onResume starting another check before the caller resumes.
            monitor.refresh()
            yield()
            assertNull(resolved)
            replies[1](UnusedAppRestrictionsState.ENABLED)
            request.join()
            assertEquals(UnusedAppRestrictionsState.ENABLED, resolved)
        } finally {
            request.cancel()
        }
    }

    @Test
    fun `failed read never becomes a saved successful confirmation`() {
        val monitor = UnusedAppRestrictionsMonitor { throw IllegalStateException("unavailable") }
        monitor.refresh()
        assertEquals(UnusedAppRestrictionsState.ERROR, monitor.state.value)
        assertFalse(monitor.state.value.isReady)
    }

    @Test
    fun `cancelled UI request does not resume when the system query completes`() = runBlocking {
        var reply: ((UnusedAppRestrictionsState) -> Unit)? = null
        val monitor = UnusedAppRestrictionsMonitor { done -> reply = done }
        var resumed = false
        val request = launch(start = CoroutineStart.UNDISPATCHED) {
            monitor.freshState()
            resumed = true
        }
        request.cancel()
        reply!!(UnusedAppRestrictionsState.DISABLED)
        request.join()
        assertFalse(resumed)
    }
}
