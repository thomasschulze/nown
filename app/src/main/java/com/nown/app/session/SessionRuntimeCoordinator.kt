package com.nown.app.session

import com.nown.app.diagnostics.DeviceDiagnostics
import com.nown.app.domain.model.FocusSession

/**
 * Single owner for session lifecycle changes.
 *
 * Every start, finish, expiry and emergency unlock goes through this
 * coordinator: it applies the [FocusSession] rules, records the focus time,
 * persists through [SessionStore] and keeps the session anchor (foreground
 * service) in step with the persisted state. UI, Activities and services never
 * change a session through the store directly.
 */
class SessionRuntimeCoordinator(
    private val sessionStore: SessionStore,
    private val serviceController: SessionServiceController,
    /** Adds a finished session to the statistics; ignores an id it has already counted. */
    private val recordFocusedSession: (sessionId: Long, focusedMillis: Long) -> Unit,
) {
    fun start(durationMinutes: Int, nowMillis: Long = System.currentTimeMillis()): FocusSession {
        val session = FocusSession.start(nowMillis, durationMinutes)
        sessionStore.save(session)
        DeviceDiagnostics.event("session.start", "start=${session.startMillis} end=${session.endMillis}")
        serviceController.start()
        return session
    }

    /** Ends the stored session now and returns its focus time; 0 without a session. */
    fun finish(nowMillis: Long = System.currentTimeMillis()): Long {
        val focusedMillis = sessionStore.storedSession()?.let { endSession(it, nowMillis) } ?: 0L
        serviceController.stop()
        return focusedMillis
    }

    /** Ends the stored session if its end has passed, counting its full planned duration. */
    fun finishExpired(nowMillis: Long = System.currentTimeMillis()): Boolean {
        val session = sessionStore.storedSession() ?: return false
        if (session.isActiveAt(nowMillis)) return false
        endSession(session, session.endMillis)
        serviceController.stop()
        return true
    }

    fun emergencyUnlock(nowMillis: Long = System.currentTimeMillis()): Boolean {
        val session = sessionStore.storedSession()?.takeIf { it.isActiveAt(nowMillis) } ?: return false
        endSession(session, nowMillis)
        serviceController.stop()
        return true
    }

    fun syncServiceState(nowMillis: Long = System.currentTimeMillis()) {
        if (sessionStore.storedSession()?.isActiveAt(nowMillis) == true) {
            serviceController.start()
        } else {
            serviceController.stop()
        }
    }

    private fun endSession(session: FocusSession, nowMillis: Long): Long {
        val focusedMillis = session.focusedMillisAt(nowMillis)
        recordFocusedSession(sessionStore.storedSessionId(), focusedMillis)
        sessionStore.clear()
        DeviceDiagnostics.event("session.end", "focusedMillis=$focusedMillis")
        return focusedMillis
    }
}
