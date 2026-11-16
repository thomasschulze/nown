package com.nown.app.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import androidx.core.graphics.drawable.toBitmap
import com.nown.app.domain.model.LaunchableApp

/** A launchable app with its icon as loaded from the package manager. */
data class InstalledApp(val app: LaunchableApp, val icon: Bitmap?)

class AppRepository(private val context: Context) {
    private val homePackages: Set<String> by lazy {
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val pm = context.packageManager
        val results = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(homeIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(homeIntent, 0)
        }
        results.mapNotNull { it.activityInfo?.packageName }.toSet()
    }

    private val protectedPackages: Set<String> by lazy {
        val pm = context.packageManager
        val heuristicProtected = queryLaunchableActivities().mapNotNull { info ->
            val packageName = info.activityInfo?.packageName ?: return@mapNotNull null
            val label = info.loadLabel(pm).toString().trim().ifBlank { packageName }
            packageName.takeIf { isEssentialApp(packageName, label) }
        }.toSet()
        ESSENTIAL_PACKAGES + homePackages + heuristicProtected + context.packageName
    }

    fun isBlockablePackage(packageName: String): Boolean = packageName !in protectedPackages

    fun loadLaunchablePackageNames(): Set<String> = queryLaunchableActivities()
        .mapNotNull { it.activityInfo?.packageName }
        .filterTo(mutableSetOf()) { it != context.packageName }

    fun loadLaunchableApps(): List<InstalledApp> {
        val pm = context.packageManager
        return queryLaunchableActivities()
            .asSequence()
            .mapNotNull { info ->
                val packageName = info.activityInfo?.packageName ?: return@mapNotNull null
                if (packageName == context.packageName) return@mapNotNull null
                val label = info.loadLabel(pm).toString().trim().ifBlank { packageName }
                val essential = isEssentialApp(packageName, label)
                val iconDrawable = runCatching { pm.getApplicationIcon(packageName) }.getOrNull()
                val icon = runCatching { iconDrawable?.toBitmap(width = 96, height = 96) }.getOrNull()
                InstalledApp(LaunchableApp(label, packageName, essential), icon)
            }
            .distinctBy { it.app.packageName }
            .sortedBy { it.app.label.lowercase() }
            .toList()
    }

    private fun queryLaunchableActivities(): List<android.content.pm.ResolveInfo> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
    }

    private fun isEssentialApp(packageName: String, label: String): Boolean {
        if (packageName in ESSENTIAL_PACKAGES) return true
        val lowerLabel = label.lowercase()
        val lowerPkg = packageName.lowercase()
        return lowerPkg.contains("dialer") || lowerPkg.contains("telecom") ||
            lowerLabel == "phone" || lowerLabel == "messages" || lowerLabel == "maps" ||
            lowerLabel == "clock" || lowerLabel == "settings" || lowerLabel == "camera"
    }

    companion object {
        private val ESSENTIAL_PACKAGES = setOf(
            "com.android.dialer",
            "com.google.android.dialer",
            "com.samsung.android.dialer",
            "com.android.phone",
            "com.google.android.apps.messaging",
            "com.android.mms",
            "com.samsung.android.messaging",
            "com.google.android.apps.maps",
            "com.google.android.deskclock",
            "com.android.deskclock",
            "com.sec.android.app.clockpackage",
            "com.android.settings",
            "com.android.camera",
            "com.google.android.GoogleCamera",
            "com.sec.android.app.camera",
        )
    }
}
