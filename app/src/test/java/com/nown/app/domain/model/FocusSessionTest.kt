package com.nown.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusSessionTest {
    @Test
    fun `duration is end minus start for a valid session`() {
        val session = FocusSession(
            startMillis = 1_000L,
            endMillis = 61_000L,
        )

        assertEquals(60_000L, session.durationMillis)
    }

    @Test
    fun `duration never becomes zero or negative`() {
        assertEquals(
            1L,
            FocusSession(startMillis = 1_000L, endMillis = 1_000L).durationMillis,
        )
        assertEquals(
            1L,
            FocusSession(startMillis = 2_000L, endMillis = 1_000L).durationMillis,
        )
    }

    @Test
    fun `start begins now and lasts the requested minutes`() {
        assertEquals(FocusSession(NOW, NOW + 25 * MINUTE), FocusSession.start(NOW, durationMinutes = 25))
    }

    @Test
    fun `start clamps the duration to one minute up to one week`() {
        assertEquals(MINUTE, FocusSession.start(NOW, durationMinutes = 0).durationMillis)
        assertEquals(MINUTE, FocusSession.start(NOW, durationMinutes = -5).durationMillis)
        assertEquals(
            FocusSession.MAX_DURATION_MINUTES * MINUTE,
            FocusSession.start(NOW, durationMinutes = FocusSession.MAX_DURATION_MINUTES + 1).durationMillis,
        )
    }

    @Test
    fun `a session is active until its end`() {
        val session = FocusSession(NOW, NOW + 10 * MINUTE)

        assertTrue(session.isActiveAt(NOW))
        assertTrue(session.isActiveAt(session.endMillis - 1))
        assertFalse(session.isActiveAt(session.endMillis))
    }

    @Test
    fun `remaining time counts down to zero and stays there`() {
        val session = FocusSession(NOW, NOW + 10 * MINUTE)

        assertEquals(10 * MINUTE, session.remainingMillisAt(NOW))
        assertEquals(MINUTE, session.remainingMillisAt(session.endMillis - MINUTE))
        assertEquals(0L, session.remainingMillisAt(session.endMillis + MINUTE))
    }

    @Test
    fun `focused time is capped at the planned end and never negative`() {
        val session = FocusSession(NOW, NOW + 10 * MINUTE)

        assertEquals(4 * MINUTE, session.focusedMillisAt(NOW + 4 * MINUTE))
        assertEquals(10 * MINUTE, session.focusedMillisAt(session.endMillis + 60 * MINUTE))
        assertEquals(0L, session.focusedMillisAt(NOW - MINUTE))
    }

    @Test
    fun `the countdown ticks exactly when the remaining whole seconds change`() {
        val session = FocusSession(NOW, NOW + 10 * MINUTE)

        // Exactly 10:00.000 left: rounded down it shows 9:59 one millisecond later.
        assertEquals(1L, session.millisUntilNextSecondAt(NOW))
        // 9:59.250 left: it shows 9:59 for another 251 ms, then 9:58.
        assertEquals(251L, session.millisUntilNextSecondAt(NOW + 750))
        // 0:00.001 left: the next tick is already past the end.
        assertEquals(2L, session.millisUntilNextSecondAt(session.endMillis - 1))
    }

    @Test
    fun `after the end the countdown ticks once per second`() {
        val session = FocusSession(NOW, NOW + 10 * MINUTE)

        assertEquals(1_000L, session.millisUntilNextSecondAt(session.endMillis))
        assertEquals(1_000L, session.millisUntilNextSecondAt(session.endMillis + 1_234))
    }

    @Test
    fun `waiting the returned time always changes the shown seconds`() {
        val session = FocusSession(NOW, NOW + 3 * MINUTE)
        var now = NOW + 17
        repeat(5) {
            val shownBefore = session.remainingMillisAt(now) / 1_000
            val wait = session.millisUntilNextSecondAt(now)
            assertEquals(shownBefore - 1, session.remainingMillisAt(now + wait) / 1_000)
            assertEquals(shownBefore, session.remainingMillisAt(now + wait - 1) / 1_000)
            now += wait
        }
    }

    @Test
    fun `restore keeps a consistent stored session`() {
        assertEquals(
            FocusSession(NOW, NOW + 10 * MINUTE),
            FocusSession.restore(NOW, NOW + 10 * MINUTE, fallbackDurationMinutes = 30),
        )
    }

    @Test
    fun `restore finds no session without an end`() {
        assertNull(FocusSession.restore(NOW, endMillis = 0L, fallbackDurationMinutes = 30))
        assertNull(FocusSession.restore(NOW, endMillis = -1L, fallbackDurationMinutes = 30))
    }

    @Test
    fun `restore rebuilds a missing or inconsistent start from the fallback duration`() {
        val end = NOW + 100 * MINUTE
        val rebuilt = FocusSession(end - 30 * MINUTE, end)

        assertEquals(rebuilt, FocusSession.restore(0L, end, fallbackDurationMinutes = 30))
        assertEquals(rebuilt, FocusSession.restore(end, end, fallbackDurationMinutes = 30))
        assertEquals(rebuilt, FocusSession.restore(end + 1, end, fallbackDurationMinutes = 30))
        assertEquals(
            FocusSession(end - MINUTE, end),
            FocusSession.restore(0L, end, fallbackDurationMinutes = 0),
        )
    }

    private companion object {
        const val MINUTE = 60_000L
        const val NOW = 1_700_000_000_000L
    }
}
