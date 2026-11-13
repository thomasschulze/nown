package com.nown.app.session

/**
 * Port to the process anchor that keeps a running session alive (the
 * foreground service). The session layer depends on this interface only, so it
 * never imports the Android service that implements it.
 */
interface SessionServiceController {
    /** Start or keep the anchor running; does nothing without an active session. */
    fun start()

    fun stop()
}
