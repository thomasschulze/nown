package com.nown.app.data

import com.nown.app.domain.model.FocusStats

class StatsRepository(
    private val dataSource: PreferencesDataSource,
) {
    fun incrementBlockedAttempt() {
        dataSource.putInt(
            PreferenceKeys.BLOCKED_ATTEMPTS,
            dataSource.int(PreferenceKeys.BLOCKED_ATTEMPTS) + 1,
        )
    }

    fun recordSession(sessionId: Long, focusedMillis: Long): Boolean {
        if (sessionId == 0L || sessionId == dataSource.long(PreferenceKeys.LAST_RECORDED_SESSION_ID, -1L)) {
            return false
        }
        dataSource.edit {
            putLong(
                PreferenceKeys.TOTAL_FOCUS_MILLIS,
                dataSource.long(PreferenceKeys.TOTAL_FOCUS_MILLIS) + focusedMillis,
            )
            putInt(PreferenceKeys.SESSION_COUNT, dataSource.int(PreferenceKeys.SESSION_COUNT) + 1)
            putLong(PreferenceKeys.LAST_RECORDED_SESSION_ID, sessionId)
        }
        return true
    }

    fun stats(): FocusStats = FocusStats(
        sessions = dataSource.int(PreferenceKeys.SESSION_COUNT),
        totalFocusMillis = dataSource.long(PreferenceKeys.TOTAL_FOCUS_MILLIS),
        blockedAttempts = dataSource.int(PreferenceKeys.BLOCKED_ATTEMPTS),
    )
}
