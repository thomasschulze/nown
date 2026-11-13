package com.nown.app.feature.session

import org.junit.Assert.assertEquals
import org.junit.Test

class EmergencyCountdownTest {
    @Test
    fun `full wait shows sixty seconds`() {
        assertEquals(60, emergencySecondsRemaining(unlockAtMillis = 60_000L, nowMillis = 0L))
    }

    @Test
    fun `partial seconds round up`() {
        assertEquals(60, emergencySecondsRemaining(unlockAtMillis = 60_000L, nowMillis = 1L))
        assertEquals(1, emergencySecondsRemaining(unlockAtMillis = 60_000L, nowMillis = 59_999L))
    }

    @Test
    fun `countdown reaches zero exactly at unlock time and stays there`() {
        assertEquals(0, emergencySecondsRemaining(unlockAtMillis = 60_000L, nowMillis = 60_000L))
        assertEquals(0, emergencySecondsRemaining(unlockAtMillis = 60_000L, nowMillis = 90_000L))
    }
}
