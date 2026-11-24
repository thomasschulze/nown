package com.nown.app.nfc

import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Where pairing a puck stands. The UI turns it into text. */
sealed interface EnrollmentStatus {
    data object Idle : EnrollmentStatus

    data object NoNfcHardware : EnrollmentStatus

    data object NfcOff : EnrollmentStatus

    /** Reader mode is armed; the next tag held to the phone becomes the puck. */
    data object Waiting : EnrollmentStatus

    data class Finished(val result: EnrollResult) : EnrollmentStatus
}

/** NFC on this phone right now, as the Activity reads it from the adapter. */
enum class NfcAvailability {
    MISSING,
    OFF,
    ON,
}

/**
 * The decisions of pairing a puck, without Android: whether reader mode should
 * listen, that one arming writes exactly one tag, and what the UI shows.
 * The Activity that hosts pairing owns the adapter, reader mode, the NFC state
 * receiver, haptics and the dispatch guard and asks this class.
 *
 * [claimTag] runs on the NFC binder thread, everything else on the main thread.
 */
class PuckEnrollment {
    private val armed = AtomicBoolean(false)
    private val mutableStatus = MutableStateFlow<EnrollmentStatus>(EnrollmentStatus.Idle)
    val status: StateFlow<EnrollmentStatus> = mutableStatus.asStateFlow()

    /** Whether reader mode should run, e.g. when the Activity resumes. */
    val isListening: Boolean get() = armed.get()

    /** Starts waiting for a puck if NFC allows it; true when reader mode should be enabled. */
    fun begin(nfc: NfcAvailability): Boolean {
        val next = when (nfc) {
            NfcAvailability.MISSING -> EnrollmentStatus.NoNfcHardware
            NfcAvailability.OFF -> EnrollmentStatus.NfcOff
            NfcAvailability.ON -> EnrollmentStatus.Waiting
        }
        armed.set(nfc == NfcAvailability.ON)
        mutableStatus.value = next
        return nfc == NfcAvailability.ON
    }

    fun cancel() {
        armed.set(false)
        mutableStatus.value = EnrollmentStatus.Idle
    }

    /**
     * Claims a discovered tag for writing. True only for the first tag after
     * [begin]: reader mode can report the same tag again while it is still
     * held, and that must not write a second token.
     */
    fun claimTag(): Boolean = armed.compareAndSet(true, false)

    fun finish(result: EnrollResult) {
        mutableStatus.value = EnrollmentStatus.Finished(result)
    }

    /** NFC was switched off in the system: stop waiting. True when an enrollment was cancelled. */
    fun onNfcTurnedOff(): Boolean {
        if (!armed.get()) return false
        cancel()
        return true
    }
}
