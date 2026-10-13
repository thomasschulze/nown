package com.nown.app.core.util

import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import com.nown.app.blocking.service.NownAccessibilityService

fun isNownAccessibilityEnabled(context: Context): Boolean {
    val accessibilityEnabled = runCatching {
        Settings.Secure.getInt(context.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED)
    }.getOrDefault(0) == 1
    if (!accessibilityEnabled) return false

    val enabledServices = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
    ) ?: return false

    val serviceClass = NownAccessibilityService::class.java
    return enabledServices.split(':').any { entry ->
        val component = ComponentName.unflattenFromString(entry)
        if (component != null) {
            component.packageName == context.packageName &&
                (component.className == serviceClass.name || component.className.endsWith(serviceClass.simpleName))
        } else {
            entry.contains(context.packageName, ignoreCase = true) &&
                entry.contains(serviceClass.simpleName, ignoreCase = true)
        }
    }
}
