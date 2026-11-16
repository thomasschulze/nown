package com.nown.app.session

import com.nown.app.domain.model.FocusSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Lifecycle rules of the coordinator against in-memory ports, without Android. */
class SessionRuntimeCoordinatorTest {
    private val store = InMemorySessionStore()
    private val anchor = RecordingAnchor()
    private val recorded = mutableListOf<Pair<Long, Long>>()
    private val coordinator = SessionRuntimeCoordinator(
        sessionStore = store,
        serviceController = anchor,
        recordFocusedSession = { id, millis -> recorded += id to millis },
    )

    @Test
    fun `start saves the session before starting the anchor`() {
        val session = coordinator.start(durationMinutes = 25, nowMillis = NOW)

        assertEquals(FocusSession(NOW, NOW + 25 * MINUTE), session)
        assertEquals(listOf("save", "anchor.start"), store.calls + anchor.calls)
        assertEquals(session, store.storedSession())
    }

    @Test
    fun `finish records the focused time under the session id, then clears and stops`() {
        store.save(FocusSession(NOW, NOW + 10 * MINUTE))

        assertEquals(4 * MINUTE, coordinator.finish(NOW + 4 * MINUTE))

        assertEquals(listOf(NOW to 4 * MINUTE), recorded)
        assertNull(store.storedSession())
        assertEquals(listOf("anchor.stop"), anchor.calls)
    }

    @Test
    fun `finish without a session records nothing and still stops the anchor`() {
        assertEquals(0L, coordinator.finish(NOW))

        assertTrue(recorded.isEmpty())
        assertEquals(listOf("anchor.stop"), anchor.calls)
    }

    @Test
    fun `finishExpired counts the full planned duration of an expired session`() {
        store.save(FocusSession(NOW, NOW + 10 * MINUTE))

        assertFalse(coordinator.finishExpired(NOW + 10 * MINUTE - 1))
        assertTrue(anchor.calls.isEmpty())

        assertTrue(coordinator.finishExpired(NOW + 60 * MINUTE))
        assertEquals(listOf(NOW to 10 * MINUTE), recorded)
        assertNull(store.storedSession())
        assertEquals(listOf("anchor.stop"), anchor.calls)
    }

    @Test
    fun `emergencyUnlock ends a running session only`() {
        assertFalse(coordinator.emergencyUnlock(NOW))

        store.save(FocusSession(NOW, NOW + 10 * MINUTE))
        assertFalse(coordinator.emergencyUnlock(NOW + 10 * MINUTE))
        assertTrue(anchor.calls.isEmpty())

        assertTrue(coordinator.emergencyUnlock(NOW + 3 * MINUTE))
        assertEquals(listOf(NOW to 3 * MINUTE), recorded)
        assertEquals(listOf("anchor.stop"), anchor.calls)
    }

    @Test
    fun `syncServiceState runs the anchor only while a session is active`() {
        coordinator.syncServiceState(NOW)
        store.save(FocusSession(NOW, NOW + 10 * MINUTE))
        coordinator.syncServiceState(NOW + MINUTE)
        coordinator.syncServiceState(NOW + 10 * MINUTE)

        assertEquals(listOf("anchor.stop", "anchor.start", "anchor.stop"), anchor.calls)
    }

    private class InMemorySessionStore : SessionStore {
        private var session: FocusSession? = null
        private var sessionId = 0L
        val calls = mutableListOf<String>()

        override fun storedSession(): FocusSession? = session

        override fun storedSessionId(): Long = sessionId

        override fun save(session: FocusSession) {
            calls += "save"
            this.session = session
            sessionId = session.startMillis
        }

        override fun clear() {
            calls += "clear"
            session = null
            sessionId = 0L
        }
    }

    private class RecordingAnchor : SessionServiceController {
        val calls = mutableListOf<String>()

        override fun start() {
            calls += "anchor.start"
        }

        override fun stop() {
            calls += "anchor.stop"
        }
    }

    private companion object {
        const val MINUTE = 60_000L
        const val NOW = 1_700_000_000_000L
    }
}
