package com.nown.app.device

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.core.net.toUri
import com.nown.app.R

/**
 * Opens a system settings page without crashing. Android does not guarantee that
 * a page exists, and a manufacturer can keep other apps out of its own pages.
 * Nown's app-details page is the fallback; if that fails too, a message says so.
 *
 * [launch] starts the intent, for callers that need the page's result.
 */
fun Context.openSettingsPage(page: Intent, launch: (Intent) -> Unit = { startActivity(it) }) {
    if (!tryLaunch(page, launch) && !tryLaunch(appDetailsIntent(), launch)) {
        Toast.makeText(this, R.string.toast_settings_page_unavailable, Toast.LENGTH_LONG).show()
    }
}

/** Android's settings page for Nown itself. */
fun Context.appDetailsIntent(): Intent =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri())

private fun tryLaunch(intent: Intent, launch: (Intent) -> Unit): Boolean = try {
    launch(intent)
    true
} catch (_: ActivityNotFoundException) {
    false
} catch (_: SecurityException) {
    false
}
