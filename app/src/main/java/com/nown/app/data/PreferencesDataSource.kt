package com.nown.app.data

import android.content.Context
import android.content.SharedPreferences

class PreferencesDataSource(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun stringSet(key: String): Set<String> = prefs.getStringSet(key, emptySet())?.toSet().orEmpty()
    fun putStringSet(key: String, value: Set<String>) = edit { putStringSet(key, value.toSet()) }

    fun int(key: String, default: Int = 0): Int = prefs.getInt(key, default)
    fun putInt(key: String, value: Int) = edit { putInt(key, value) }

    fun long(key: String, default: Long = 0L): Long = prefs.getLong(key, default)
    fun string(key: String): String? = prefs.getString(key, null)
    fun boolean(key: String, default: Boolean = false): Boolean = prefs.getBoolean(key, default)
    fun putBoolean(key: String, value: Boolean) = edit { putBoolean(key, value) }

    fun edit(block: SharedPreferences.Editor.() -> Unit) {
        val editor = prefs.edit()
        editor.block()
        editor.commit()
    }

    companion object {
        private const val PREFS_NAME = "nown_prefs"
    }
}
