package com.nown.app.device

import androidx.core.content.UnusedAppRestrictionsConstants
import com.nown.app.domain.model.UnusedAppRestrictionsState
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UnusedAppRestrictionsMonitorTest {
    @Test
    fun `platform status without a system exemption requires disabled or unavailable restrictions`() {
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
    fun `native Android accessibility exemption satisfies setup without overriding other results`() {
        for (status in listOf(UnusedAppRestrictionsConstants.API_30, UnusedAppRestrictionsConstants.API_31)) {
            val result = UnusedAppRestrictionsMonitor.fromPlatformStatus(status, accessibilityExempt = true)
            assertEquals(UnusedAppRestrictionsState.SYSTEM_EXEMPT, result)
            assertTrue(result.isReady)
            assertFalse(UnusedAppRestrictionsMonitor.fromPlatformStatus(status, accessibilityExempt = false).isReady)
        }
        for (status in listOf(
            UnusedAppRestrictionsConstants.API_30_BACKPORT,
            UnusedAppRestrictionsConstants.ERROR,
            UnusedAppRestrictionsConstants.DISABLED,
            UnusedAppRestrictionsConstants.FEATURE_NOT_AVAILABLE,
            -1,
        )) {
            assertEquals(
                UnusedAppRestrictionsMonitor.fromPlatformStatus(status),
                UnusedAppRestrictionsMonitor.fromPlatformStatus(status, accessibilityExempt = true),
            )
        }
    }

    @Test
    fun `losing the system exemption invalidates readiness on refresh`() {
        var result = UnusedAppRestrictionsState.SYSTEM_EXEMPT
        val monitor = UnusedAppRestrictionsMonitor { it(result) }
        monitor.refresh()
        assertTrue(monitor.state.value.isReady)
        result = UnusedAppRestrictionsState.ENABLED
        monitor.refresh()
        assertFalse(monitor.state.value.isReady)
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
