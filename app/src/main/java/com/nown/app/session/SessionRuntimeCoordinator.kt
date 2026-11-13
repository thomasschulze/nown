package com.nown.app.session

import com.nown.app.data.SessionRepository
import com.nown.app.domain.model.FocusSession

/**
 * Single owner for session lifecycle changes.
 *
 * SessionRepository remains the source of truth for persisted session state.
 * Every start, finish, expiry and emergency unlock goes through this
 * coordinator, so the session anchor (foreground service) always follows the
 * persisted state. UI, Activities and services never change a session through
 * the repository directly.
 */
class SessionRuntimeCoordinator(
    private val sessionRepository: SessionRepository,
    private val serviceController: SessionServiceController,
) {
    fun start(durationMinutes: Int): FocusSession {
        val session = sessionRepository.start(durationMinutes)
        serviceController.start()
        return session
    }

    fun finish(nowMillis: Long = System.currentTimeMillis()): Long {
        val focusedMillis = sessionRepository.finish(nowMillis)
        serviceController.stop()
        return focusedMillis
    }

    fun finishExpired(nowMillis: Long = System.currentTimeMillis()): Boolean {
        val finished = sessionRepository.finishExpired(nowMillis)
        if (finished) {
            serviceController.stop()
        }
        return finished
    }

    fun emergencyUnlock(): Boolean {
        val unlocked = sessionRepository.emergencyUnlock()
        if (unlocked) {
            serviceController.stop()
        }
        return unlocked
    }

    fun syncServiceState() {
        if (sessionRepository.isActive()) {
            serviceController.start()
        } else {
            serviceController.stop()
        }
    }
}
