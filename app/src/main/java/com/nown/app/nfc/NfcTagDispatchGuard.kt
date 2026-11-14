package com.nown.app.nfc

import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Handler
import android.os.Looper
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

    /**
     * Ignores [tag] until it has left the NFC field, so one physical tap (or a
     * long hold) is handled once: Android is asked to suppress the tag and
     * re-arm after [TAG_REMOVAL_DEBOUNCE_MS] without it; if an OEM does not
     * honour that, the process-local guard still absorbs duplicate dispatches
     * for [FALLBACK_DUPLICATE_GUARD_MS].
     */
    fun suppressUntilRemoved(adapter: NfcAdapter?, tag: Tag?) {
        tag ?: return
        val id = suppress(tag, FALLBACK_DUPLICATE_GUARD_MS) ?: return
        adapter ?: return
        runCatching {
            adapter.ignore(
                tag,
                TAG_REMOVAL_DEBOUNCE_MS,
                { release(id) },
                Handler(Looper.getMainLooper()),
            )
        }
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

    private const val TAG_REMOVAL_DEBOUNCE_MS = 650
    private const val FALLBACK_DUPLICATE_GUARD_MS = 3_000L
}
