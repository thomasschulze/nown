package com.nown.app.data

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class PreferencesDataSource(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val mutableRevision = MutableStateFlow(0L)

    /**
     * Counts committed writes. Every write in the process goes through [edit] (UI,
     * both services, NFC pairing), so the UI can observe stored data without
     * being told after each change. Raising it is all a write costs: readers
     * that care collect it and read on their own thread.
     */
    val revision: StateFlow<Long> = mutableRevision.asStateFlow()

    fun stringSet(key: String): Set<String> = prefs.getStringSet(key, emptySet())?.toSet().orEmpty()
    fun putStringSet(key: String, value: Set<String>) = edit { putStringSet(key, value.toSet()) }

    fun int(key: String, default: Int = 0): Int = prefs.getInt(key, default)
    fun putInt(key: String, value: Int) = edit { putInt(key, value) }

    fun long(key: String, default: Long = 0L): Long = prefs.getLong(key, default)
    fun string(key: String): String? = prefs.getString(key, null)
    fun boolean(key: String, default: Boolean = false): Boolean = prefs.getBoolean(key, default)
    fun putBoolean(key: String, value: Boolean) = edit { putBoolean(key, value) }

    // commit(), not apply(): session state must be on disk before the call
    // returns. HyperOS kills Nown's process aggressively; with apply() a session
    // started just before that could be lost and the blocker would stop.
    @SuppressLint("ApplySharedPref")
    fun edit(block: SharedPreferences.Editor.() -> Unit) {
        val editor = prefs.edit()
        editor.block()
        editor.commit()
        mutableRevision.update { it + 1 }
    }

    companion object {
        private const val PREFS_NAME = "nown_prefs"
    }
}
