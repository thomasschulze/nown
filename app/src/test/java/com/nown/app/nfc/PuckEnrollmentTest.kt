package com.nown.app.nfc

import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PuckEnrollmentTest {
    private val enrollment = PuckEnrollment()

    @Test
    fun `nothing happens before pairing starts`() {
        assertEquals(EnrollmentStatus.Idle, enrollment.status.value)
        assertFalse(enrollment.isListening)
        assertFalse(enrollment.claimTag())
    }

    @Test
    fun `without NFC hardware or with NFC off pairing does not listen`() {
        assertFalse(enrollment.begin(NfcAvailability.MISSING))
        assertEquals(EnrollmentStatus.NoNfcHardware, enrollment.status.value)
        assertFalse(enrollment.isListening)

        assertFalse(enrollment.begin(NfcAvailability.OFF))
        assertEquals(EnrollmentStatus.NfcOff, enrollment.status.value)
        assertFalse(enrollment.isListening)
    }

    @Test
    fun `with NFC on pairing waits for a puck`() {
        assertTrue(enrollment.begin(NfcAvailability.ON))

        assertEquals(EnrollmentStatus.Waiting, enrollment.status.value)
        assertTrue(enrollment.isListening)
    }

    @Test
    fun `one arming writes exactly one tag`() {
        enrollment.begin(NfcAvailability.ON)

        assertTrue(enrollment.claimTag())
        // The same tag reported again while it is still held.
        assertFalse(enrollment.claimTag())
        assertFalse(enrollment.isListening)
    }

    @Test
    fun `tags reported at the same time are claimed once`() {
        enrollment.begin(NfcAvailability.ON)
        val start = CountDownLatch(1)
        val claimed = AtomicInteger()
        val pool = Executors.newFixedThreadPool(8)
        repeat(8) {
            pool.execute {
                start.await()
                if (enrollment.claimTag()) claimed.incrementAndGet()
            }
        }

        start.countDown()
        pool.shutdown()
        assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
        assertEquals(1, claimed.get())
    }

    @Test
    fun `the result is shown until pairing starts again or is cancelled`() {
        enrollment.begin(NfcAvailability.ON)
        enrollment.claimTag()
        enrollment.finish(EnrollResult.Success("NW-1A2B-3C4D"))

        assertEquals(EnrollmentStatus.Finished(EnrollResult.Success("NW-1A2B-3C4D")), enrollment.status.value)
        assertFalse(enrollment.isListening)

        enrollment.cancel()
        assertEquals(EnrollmentStatus.Idle, enrollment.status.value)
    }

    @Test
    fun `a failed write can be retried`() {
        enrollment.begin(NfcAvailability.ON)
        enrollment.claimTag()
        enrollment.finish(EnrollResult.WriteProtected)

        assertTrue(enrollment.begin(NfcAvailability.ON))
        assertTrue(enrollment.claimTag())
    }

    @Test
    fun `cancelling stops listening`() {
        enrollment.begin(NfcAvailability.ON)

        enrollment.cancel()

        assertEquals(EnrollmentStatus.Idle, enrollment.status.value)
        assertFalse(enrollment.isListening)
        assertFalse(enrollment.claimTag())
    }

    @Test
    fun `turning NFC off cancels a waiting enrollment only`() {
        assertFalse(enrollment.onNfcTurnedOff())

        enrollment.begin(NfcAvailability.ON)
        assertTrue(enrollment.onNfcTurnedOff())
        assertEquals(EnrollmentStatus.Idle, enrollment.status.value)

        enrollment.begin(NfcAvailability.ON)
        enrollment.claimTag()
        enrollment.finish(EnrollResult.Success("NW-1A2B-3C4D"))
        // Already finished: the result stays visible.
        assertFalse(enrollment.onNfcTurnedOff())
        assertEquals(EnrollmentStatus.Finished(EnrollResult.Success("NW-1A2B-3C4D")), enrollment.status.value)
    }
}
