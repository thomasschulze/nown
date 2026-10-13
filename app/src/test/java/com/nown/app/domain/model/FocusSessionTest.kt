package com.nown.app.domain.model

import org.junit.Assert.assertEquals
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
}
