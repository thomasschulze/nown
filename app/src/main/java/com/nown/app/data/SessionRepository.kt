package com.nown.app.data

import com.nown.app.domain.model.FocusSession
import com.nown.app.session.SessionStore

/**
 * Persists the one focus session and answers read-only questions about it.
 *
 * Changes are written only by `SessionRuntimeCoordinator` through
 * [SessionStore]; everyone else reads. The rules live in [FocusSession].
 */
class SessionRepository(
    private val dataSource: PreferencesDataSource,
    private val settingsRepository: SettingsRepository,
    private val onSessionChanged: () -> Unit,
) : SessionStore {
    /**
     * The persisted session, even if its end time has passed and it has not been
     * finished yet. Use it only to finish or clean up a session; for "is a
     * session running" use [activeSession] or [isActive].
     */
    override fun storedSession(): FocusSession? = FocusSession.restore(
        startMillis = dataSource.long(PreferenceKeys.LOCK_START_MILLIS),
        endMillis = dataSource.long(PreferenceKeys.LOCK_END_MILLIS),
        fallbackDurationMinutes = settingsRepository.defaultDurationMinutes(),
    )

    override fun storedSessionId(): Long = dataSource.long(PreferenceKeys.SESSION_ID)

    override fun save(session: FocusSession) {
        dataSource.edit {
            putLong(PreferenceKeys.LOCK_START_MILLIS, session.startMillis)
            putLong(PreferenceKeys.LOCK_END_MILLIS, session.endMillis)
            putLong(PreferenceKeys.SESSION_ID, session.startMillis)
        }
        onSessionChanged()
    }

    override fun clear() {
        dataSource.edit {
            putLong(PreferenceKeys.LOCK_START_MILLIS, 0L)
            putLong(PreferenceKeys.LOCK_END_MILLIS, 0L)
            putLong(PreferenceKeys.SESSION_ID, 0L)
        }
        onSessionChanged()
    }

    /** The running session, or null when none is stored or its end time has passed. */
    fun activeSession(nowMillis: Long = System.currentTimeMillis()): FocusSession? =
        storedSession()?.takeIf { it.isActiveAt(nowMillis) }

    fun isActive(nowMillis: Long = System.currentTimeMillis()): Boolean = activeSession(nowMillis) != null

    fun remainingMillis(nowMillis: Long = System.currentTimeMillis()): Long =
        storedSession()?.remainingMillisAt(nowMillis) ?: 0L
}
