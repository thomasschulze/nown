package com.nown.app.session

import com.nown.app.domain.model.FocusSession

/**
 * Port to the persisted session. The coordinator owns every change and the
 * rules behind it; the store only keeps one session across process death.
 * The data layer implements it, so the session layer never imports storage.
 */
interface SessionStore {
    /** The persisted session, even if its end has passed and it was not finished yet. */
    fun storedSession(): FocusSession?

    /** Identifies the stored session, so its focus time is counted once; 0 without one. */
    fun storedSessionId(): Long

    /** Replaces the stored session; it must be durable when this returns. */
    fun save(session: FocusSession)

    fun clear()
}
