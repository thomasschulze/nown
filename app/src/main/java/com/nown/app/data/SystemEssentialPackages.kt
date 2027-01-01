package com.nown.app.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.provider.Telephony
import android.telecom.TelecomManager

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

    fun read(): Set<String> = buildSet {
        addAll(lookUp { dialers() })
        addAll(lookUp { setOfNotNull(Telephony.Sms.getDefaultSmsPackage(context)) })
        ESSENTIAL_INTENTS.forEach { intent -> addAll(lookUp { handlers(intent) }) }
        addAll(lookUp { homeLaunchers() })
    }

    /** One failing system service must not hide what the others answer. */
    private fun lookUp(query: () -> Set<String>): Set<String> = runCatching(query).getOrDefault(emptySet())

    /** The preinstalled dialer stays essential next to another default: Android falls back to it. */
    private fun dialers(): Set<String> {
        val telecom = context.getSystemService(TelecomManager::class.java) ?: return emptySet()
        val preinstalled = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) telecom.systemDialerPackage else null
        return setOfNotNull(telecom.defaultDialerPackage, preinstalled)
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
            Intent(Settings.ACTION_SETTINGS),
            Intent(AlarmClock.ACTION_SHOW_ALARMS),
            Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
            Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0")),
        )
    }
}
