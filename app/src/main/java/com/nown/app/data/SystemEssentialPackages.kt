package com.nown.app.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.provider.Telephony
import android.telecom.TelecomManager
import androidx.core.net.toUri

/**
 * Asks Android which apps are the phone, messages, clock, settings, camera, maps
 * and home apps right now. Names and labels differ by manufacturer and language;
 * these answers do not.
 *
 * Needs no permission. Apps that can be selected are visible through the launcher
 * entry in the manifest's `<queries>`; the other entries there cover what is asked here.
 */
class SystemEssentialPackages(private val context: Context) {
    private val packageManager = context.packageManager

    /** One query per kind of app, for [ProtectedPackages]. */
    val queries: List<() -> Set<String>?> = buildList {
        // Null also when the phone service does not answer, so it counts as no answer.
        add { context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage?.let(::setOf) }
        add { Telephony.Sms.getDefaultSmsPackage(context)?.let(::setOf) }
        ESSENTIAL_INTENTS.forEach { intent -> add { handlers(intent) } }
        add { homeLaunchers() }
    }

    /**
     * The app Android opens for [intent], and every preinstalled one that could. Not
     * every handler: any app may declare these intents and would escape being paused.
     *
     * Without a default, Android answers with its app chooser. That does no harm
     * here, as the chooser is no app that can be selected.
     */
    private fun handlers(intent: Intent): Set<String> {
        val opened = packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        val preinstalled = packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
            .filter { it.activityInfo.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0 }
        return (preinstalled + listOfNotNull(opened)).mapTo(mutableSetOf()) { it.activityInfo.packageName }
    }

    private fun homeLaunchers(): Set<String> =
        packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
            .mapTo(mutableSetOf()) { it.activityInfo.packageName }

    private companion object {
        // Keep in step with <queries> in the manifest.
        val ESSENTIAL_INTENTS = listOf(
            // The preinstalled phone app stays essential next to another default.
            Intent(Intent.ACTION_DIAL),
            Intent(Settings.ACTION_SETTINGS),
            Intent(AlarmClock.ACTION_SHOW_ALARMS),
            Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
            Intent(Intent.ACTION_VIEW, "geo:0,0".toUri()),
        )
    }
}
