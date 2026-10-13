package com.nown.app.nfc

import android.nfc.Tag
import android.os.SystemClock

/**
 * Process-local guard for a physical tag that has just been handled.
 *
 * A tag can be rediscovered immediately when reader mode is disabled while the
 * user is still holding it against the phone. Sharing this guard between
 * enrollment and normal unlock dispatch prevents one physical interaction from
 * being interpreted twice.
 */
object NfcTagDispatchGuard {
    private val lock = Any()
    private var suppressedTagId: String? = null
    private var fallbackSuppressionUntil = 0L

    fun isSuppressed(tag: Tag?): Boolean {
        val id = tag?.id?.toHexKey() ?: return false
        val now = SystemClock.elapsedRealtime()
        synchronized(lock) {
            return id == suppressedTagId && now < fallbackSuppressionUntil
        }
    }

    fun suppress(tag: Tag?, fallbackDurationMs: Long): String? {
        val id = tag?.id?.toHexKey() ?: return null
        synchronized(lock) {
            suppressedTagId = id
            fallbackSuppressionUntil = SystemClock.elapsedRealtime() + fallbackDurationMs
        }
        return id
    }

    fun release(tagId: String) {
        synchronized(lock) {
            if (suppressedTagId == tagId) {
                suppressedTagId = null
                fallbackSuppressionUntil = 0L
            }
        }
    }

    private fun ByteArray.toHexKey(): String = joinToString(separator = "") { byte ->
        "%02X".format(byte.toInt() and 0xFF)
    }
}
