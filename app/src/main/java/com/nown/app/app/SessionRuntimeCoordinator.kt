package com.nown.app.app

import android.content.Context
import com.nown.app.blocking.service.SessionForegroundService
import com.nown.app.data.SessionRepository
import com.nown.app.domain.model.FocusSession

/**
 * Single owner for session lifecycle side effects outside the blocking engine.
 *
 * SessionRepository remains the source of truth for persisted session state.
 * This coordinator keeps the foreground service in sync with that state so UI,
 * Activity and Accessibility entry points do not start/stop the service directly.
 */
class SessionRuntimeCoordinator(
    context: Context,
    private val sessionRepository: SessionRepository,
) {
    private val appContext = context.applicationContext

    fun start(durationMinutes: Int): FocusSession {
        val session = sessionRepository.start(durationMinutes)
        SessionForegroundService.start(appContext)
        return session
    }

    fun finish(nowMillis: Long = System.currentTimeMillis()): Long {
        val focusedMillis = sessionRepository.finish(nowMillis)
        SessionForegroundService.stop(appContext)
        return focusedMillis
    }

    fun finishExpired(nowMillis: Long = System.currentTimeMillis()): Boolean {
        val finished = sessionRepository.finishExpired(nowMillis)
        if (finished) {
            SessionForegroundService.stop(appContext)
        }
        return finished
    }

    fun emergencyUnlock(): Boolean {
        val unlocked = sessionRepository.emergencyUnlock()
        if (unlocked) {
            SessionForegroundService.stop(appContext)
        }
        return unlocked
    }

    fun syncServiceState() {
        if (sessionRepository.isActive()) {
            SessionForegroundService.start(appContext)
        } else {
            SessionForegroundService.stop(appContext)
        }
    }
}
