package com.nown.app.core.util

import android.content.ComponentName
import android.content.Context
import android.provider.Settings

/**
 * Whether the user has enabled [service] in the system accessibility settings.
 *
 * The caller names the service, so this utility does not depend on the
 * blocking package that implements it.
 */
fun isAccessibilityServiceEnabled(context: Context, service: ComponentName): Boolean {
    val accessibilityEnabled = runCatching {
        Settings.Secure.getInt(context.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED)
    }.getOrDefault(0) == 1
    if (!accessibilityEnabled) return false

    val enabledServices = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
    ) ?: return false

    val simpleName = service.className.substringAfterLast('.')
    return enabledServices.split(':').any { entry ->
        val component = ComponentName.unflattenFromString(entry)
        if (component != null) {
            component.packageName == service.packageName &&
                (component.className == service.className || component.className.endsWith(simpleName))
        } else {
            entry.contains(service.packageName, ignoreCase = true) &&
                entry.contains(simpleName, ignoreCase = true)
        }
    }
}
