package com.nown.app.blocking.detector

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

class AccessibilityDetector(
    private val service: AccessibilityService,
) {
    fun eventPackage(event: AccessibilityEvent?): String? =
        event?.packageName?.toString()?.takeIf { it.isNotBlank() }

    fun activeWindowPackage(excludedPackage: String, transientPackages: Set<String>): String? {
        val rootPackage = runCatching {
            service.rootInActiveWindow?.packageName?.toString()
        }.getOrNull()
        if (!rootPackage.isNullOrBlank() && rootPackage != excludedPackage) return rootPackage

        return runCatching {
            service.windows
                .asSequence()
                .mapNotNull { window ->
                    val pkg = window.root?.packageName?.toString()
                    if (pkg.isNullOrBlank() || pkg == excludedPackage) null else window.layer to pkg
                }
                .sortedByDescending { it.first }
                .map { it.second }
                .firstOrNull { it !in transientPackages }
        }.getOrNull()
    }
}
