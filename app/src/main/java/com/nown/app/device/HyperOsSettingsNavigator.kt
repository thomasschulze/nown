package com.nown.app.device

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.net.toUri

/**
 * Best-effort navigation into HyperOS reliability settings.
 *
 * Xiaomi does not expose a stable public API for Background autostart status, so
 * Nown never treats opening this screen as proof that autostart is enabled.
 * Unsupported OEM routes fall back to Nown's regular app-details page.
 */
object HyperOsSettingsNavigator {
    fun batteryIntent(context: Context): Intent = appDetailsIntent(context)

    fun autostartIntent(context: Context): Intent {
        val candidates = listOf(
            Intent("miui.intent.action.OP_AUTO_START").setPackage("com.miui.securitycenter"),
            Intent().setComponent(
                ComponentName(
                    "com.miui.securitycenter",
                    "com.miui.permcenter.autostart.AutoStartManagementActivity",
                ),
            ),
        )
        return candidates.firstOrNull { intent ->
            intent.resolveActivity(context.packageManager) != null
        } ?: appDetailsIntent(context)
    }

    private fun appDetailsIntent(context: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = "package:${context.packageName}".toUri()
        }
}
