package com.nown.app.session

import com.nown.app.data.PreferenceKeys
import com.nown.app.data.PreferencesDataSource
import com.nown.app.data.SessionRepository
import com.nown.app.data.SettingsRepository
import com.nown.app.data.StatsRepository
import com.nown.app.domain.model.FocusSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * The whole session stack as AppContainer wires it, on real SharedPreferences:
 * the coordinator, the persisted session, focus statistics and the anchor.
 */
@RunWith(RobolectricTestRunner::class)
class SessionLifecycleTest {
    private val dataSource = PreferencesDataSource(RuntimeEnvironment.getApplication())
    private val settings = SettingsRepository(dataSource)
    private val stats = StatsRepository(dataSource)
    private var sessionChanges = 0
    private val repository = SessionRepository(
        dataSource = dataSource,
        settingsRepository = settings,
        onSessionChanged = { sessionChanges++ },
    )
    private val anchor = RecordingServiceController(isSessionActive = repository::isActive)
    private val coordinator = SessionRuntimeCoordinator(
        sessionStore = repository,
        serviceController = anchor,
        recordFocusedSession = stats::recordSession,
    )

    @Test
    fun `start persists the session, notifies once and starts the anchor`() {
        val session = coordinator.start(durationMinutes = 25)

        assertEquals(25 * MINUTE, session.endMillis - session.startMillis)
        assertEquals(session, repository.storedSession())
        assertTrue(repository.isActive(session.startMillis))
        assertEquals(1, sessionChanges)
        assertEquals(1, anchor.starts)
    }

    @Test
    fun `start clamps the duration to one minute up to one week`() {
        val tooShort = coordinator.start(durationMinutes = 0)
        assertEquals(MINUTE, tooShort.durationMillis)

        val tooLong = coordinator.start(durationMinutes = FocusSession.MAX_DURATION_MINUTES + 1)
        assertEquals(FocusSession.MAX_DURATION_MINUTES * MINUTE, tooLong.durationMillis)
    }

    @Test
    fun `finish records the focused time, clears the session and stops the anchor`() {
        val session = coordinator.start(durationMinutes = 10)

        val focused = coordinator.finish(session.startMillis + 4 * MINUTE)

        assertEquals(4 * MINUTE, focused)
        assertEquals(1, stats.stats().sessions)
        assertEquals(4 * MINUTE, stats.stats().totalFocusMillis)
        assertNull(repository.storedSession())
        assertFalse(repository.isActive(session.startMillis))
        assertEquals(2, sessionChanges)
        assertEquals(1, anchor.stops)
    }

    @Test
    fun `finish never counts more than the planned duration or less than zero`() {
        val late = coordinator.start(durationMinutes = 10)
        assertEquals(10 * MINUTE, coordinator.finish(late.endMillis + 60 * MINUTE))

        // The wall clock can jump backwards while a session runs.
        val early = coordinator.start(durationMinutes = 10)
        assertEquals(0L, coordinator.finish(early.startMillis - MINUTE))
    }

    @Test
    fun `finish without a session records nothing but still stops the anchor`() {
        assertEquals(0L, coordinator.finish())

        assertEquals(0, stats.stats().sessions)
        assertEquals(0, sessionChanges)
        assertEquals(1, anchor.stops)
    }

    @Test
    fun `finishExpired keeps a running session`() {
        val session = coordinator.start(durationMinutes = 10)

        assertFalse(coordinator.finishExpired(session.endMillis - 1))

        assertEquals(session, repository.storedSession())
        assertEquals(0, stats.stats().sessions)
        assertEquals(0, anchor.stops)
    }

    @Test
    fun `finishExpired ends an expired session with its full planned duration`() {
        val session = coordinator.start(durationMinutes = 10)

        assertTrue(coordinator.finishExpired(session.endMillis + 5 * MINUTE))

        assertNull(repository.storedSession())
        assertEquals(10 * MINUTE, stats.stats().totalFocusMillis)
        assertEquals(1, anchor.stops)
        assertFalse(coordinator.finishExpired(session.endMillis + 5 * MINUTE))
    }

    @Test
    fun `emergencyUnlock ends only a running session`() {
        assertFalse(coordinator.emergencyUnlock())
        assertEquals(0, anchor.stops)

        coordinator.start(durationMinutes = 10)
        assertTrue(coordinator.emergencyUnlock())

        assertNull(repository.storedSession())
        assertEquals(1, stats.stats().sessions)
        assertEquals(1, anchor.stops)
    }

    @Test
    fun `syncServiceState follows the persisted session`() {
        coordinator.syncServiceState()
        assertEquals(0, anchor.starts)
        assertEquals(1, anchor.stops)

        coordinator.start(durationMinutes = 10)
        coordinator.syncServiceState()
        assertEquals(2, anchor.starts)
    }

    @Test
    fun `reads distinguish a stored session from a running one`() {
        val session = coordinator.start(durationMinutes = 10)

        assertEquals(session, repository.activeSession(session.endMillis - 1))
        assertEquals(MINUTE, repository.remainingMillis(session.endMillis - MINUTE))

        assertNull(repository.activeSession(session.endMillis))
        assertFalse(repository.isActive(session.endMillis))
        assertEquals(0L, repository.remainingMillis(session.endMillis + MINUTE))
        assertEquals(session, repository.storedSession())
    }

    @Test
    fun `a stored session without a valid start falls back to the default duration`() {
        settings.setDefaultDurationMinutes(30)
        dataSource.edit {
            putLong(PreferenceKeys.LOCK_START_MILLIS, 0L)
            putLong(PreferenceKeys.LOCK_END_MILLIS, 100 * MINUTE)
        }

        assertEquals(FocusSession(70 * MINUTE, 100 * MINUTE), repository.storedSession())
    }

    private class RecordingServiceController(private val isSessionActive: () -> Boolean) : SessionServiceController {
        var starts = 0
        var stops = 0

        // Like the real controller, which never starts the anchor without a session.
        override fun start() {
            if (isSessionActive()) starts++
        }

        override fun stop() {
            stops++
        }
    }

    private companion object {
        const val MINUTE = 60_000L
    }
}
