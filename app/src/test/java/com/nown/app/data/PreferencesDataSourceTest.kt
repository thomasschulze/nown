package com.nown.app.data

import com.nown.app.domain.model.FocusSession
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** The write counter the UI observes, on real SharedPreferences. */
@RunWith(RobolectricTestRunner::class)
class PreferencesDataSourceTest {
    private val dataSource = PreferencesDataSource(RuntimeEnvironment.getApplication())
    private val settings = SettingsRepository(dataSource)

    @Test
    fun `every write path raises the revision once`() {
        val sessions = SessionRepository(dataSource, settings, onSessionChanged = {})
        val stats = StatsRepository(dataSource)
        val pairing = PuckPairingRepository(dataSource)
        val writes = listOf<() -> Unit>(
            { settings.setSelectedPackages(setOf("com.example.chat")) },
            { settings.setDefaultDurationMinutes(45) },
            { settings.setOnboardingCompleted(true) },
            { settings.setHyperOsAutostartConfirmed(true) },
            { sessions.save(FocusSession(startMillis = 1_000L, endMillis = 61_000L)) },
            { sessions.clear() },
            { stats.incrementBlockedAttempt() },
            { stats.recordSession(sessionId = 1_000L, focusedMillis = 60_000L) },
            { pairing.save(tokenHash = "aGFzaA==", displayId = "NW-1A2B-3C4D") },
        )

        writes.forEachIndexed { index, write ->
            val before = dataSource.revision.value
            write()
            assertEquals("write #$index", before + 1, dataSource.revision.value)
        }
    }

    @Test
    fun `writes from several threads are all counted`() {
        val pool = Executors.newFixedThreadPool(4)
        val start = CountDownLatch(1)
        repeat(40) { index ->
            pool.execute {
                start.await()
                dataSource.putInt("test_key_$index", index)
            }
        }

        start.countDown()
        pool.shutdown()
        assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
        assertEquals(40L, dataSource.revision.value)
    }
}
