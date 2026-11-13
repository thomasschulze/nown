package com.nown.app.data

import com.nown.app.domain.model.FocusSession
import com.nown.app.diagnostics.DeviceDiagnostics
import kotlin.math.min

class SessionRepository(
    private val dataSource: PreferencesDataSource,
    private val settingsRepository: SettingsRepository,
    private val statsRepository: StatsRepository,
    private val onSessionChanged: () -> Unit,
) {
    fun start(durationMinutes: Int, nowMillis: Long = System.currentTimeMillis()): FocusSession {
        val safeMinutes = durationMinutes.coerceIn(1, SettingsRepository.MAX_MINUTES)
        val session = FocusSession(
            startMillis = nowMillis,
            endMillis = nowMillis + safeMinutes * 60_000L,
        )
        dataSource.edit {
            putLong(PreferenceKeys.LOCK_START_MILLIS, session.startMillis)
            putLong(PreferenceKeys.LOCK_END_MILLIS, session.endMillis)
            putLong(PreferenceKeys.SESSION_ID, nowMillis)
            putInt(PreferenceKeys.DEFAULT_DURATION_MINUTES, safeMinutes)
        }
        DeviceDiagnostics.event("session.start", "start=${session.startMillis} end=${session.endMillis}")
        onSessionChanged()
        return session
    }

    /**
     * The persisted session, even if its end time has passed and it has not been
     * finished yet. Use it only to finish or clean up a session; for "is a
     * session running" use [activeSession] or [isActive].
     */
    fun storedSession(): FocusSession? {
        val end = dataSource.long(PreferenceKeys.LOCK_END_MILLIS)
        if (end <= 0L) return null
        var start = dataSource.long(PreferenceKeys.LOCK_START_MILLIS)
        if (start !in 1..<end) {
            start = end - settingsRepository.defaultDurationMinutes().coerceAtLeast(1) * 60_000L
        }
        return FocusSession(start, end)
    }

    /** The running session, or null when none is stored or its end time has passed. */
    fun activeSession(nowMillis: Long = System.currentTimeMillis()): FocusSession? =
        storedSession()?.takeIf { nowMillis < it.endMillis }

    fun isActive(nowMillis: Long = System.currentTimeMillis()): Boolean =
        dataSource.long(PreferenceKeys.LOCK_END_MILLIS) > nowMillis

    fun remainingMillis(nowMillis: Long = System.currentTimeMillis()): Long =
        (dataSource.long(PreferenceKeys.LOCK_END_MILLIS) - nowMillis).coerceAtLeast(0L)

    fun finish(nowMillis: Long = System.currentTimeMillis()): Long {
        val session = storedSession() ?: return 0L
        val sessionId = dataSource.long(PreferenceKeys.SESSION_ID)
        val focusedMillis = (min(nowMillis, session.endMillis) - session.startMillis).coerceAtLeast(0L)
        statsRepository.recordSession(sessionId, focusedMillis)
        clearActiveSession()
        DeviceDiagnostics.event("session.end", "focusedMillis=$focusedMillis")
        return focusedMillis
    }

    fun finishExpired(nowMillis: Long = System.currentTimeMillis()): Boolean {
        val session = storedSession() ?: return false
        if (nowMillis < session.endMillis) return false
        finish(session.endMillis)
        return true
    }

    fun emergencyUnlock(): Boolean {
        if (!isActive()) return false
        finish()
        return true
    }

    private fun clearActiveSession() {
        dataSource.edit {
            putLong(PreferenceKeys.LOCK_START_MILLIS, 0L)
            putLong(PreferenceKeys.LOCK_END_MILLIS, 0L)
            putLong(PreferenceKeys.SESSION_ID, 0L)
        }
        onSessionChanged()
    }
}
