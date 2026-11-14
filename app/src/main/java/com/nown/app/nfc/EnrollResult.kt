package com.nown.app.nfc

/** Outcome of writing a new token to a puck. The UI turns it into text. */
sealed interface EnrollResult {
    data class Success(val displayId: String) : EnrollResult

    data object WriteProtected : EnrollResult

    data object InsufficientStorage : EnrollResult

    /** The tag supports neither NDEF nor NDEF formatting. */
    data object NotSupported : EnrollResult

    /** Writing failed with an I/O or tag error; [reason] is the technical detail. */
    data class Failed(val reason: String) : EnrollResult
}
