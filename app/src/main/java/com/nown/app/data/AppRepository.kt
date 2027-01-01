package com.nown.app.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.os.SystemClock
import androidx.core.graphics.drawable.toBitmap
import com.nown.app.domain.model.LaunchableApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor

/** A launchable app with its icon as loaded from the package manager. */
data class InstalledApp(val app: LaunchableApp, val icon: Bitmap?)

class AppRepository(private val context: Context) {
    private val protectedPackages = ProtectedPackages(
        ownPackage = context.packageName,
        systemQueries = SystemEssentialPackages(context).queries,
        refreshExecutor = Dispatchers.IO.asExecutor(),
        elapsedRealtime = SystemClock::elapsedRealtime,
    )

    fun isBlockablePackage(packageName: String): Boolean = packageName !in protectedPackages

    /**
     * Also asks the system again which apps are essential, so a selection cleaned
     * with this list is judged by today's default apps.
     */
    fun loadLaunchablePackageNames(): Set<String> {
        protectedPackages.refresh()
        return queryLaunchableActivities()
            .mapNotNull { it.activityInfo?.packageName }
            .filterTo(mutableSetOf()) { it != context.packageName }
    }

    fun loadLaunchableApps(): List<InstalledApp> {
        val pm = context.packageManager
        protectedPackages.refresh()
        return queryLaunchableActivities()
            .asSequence()
            .mapNotNull { info ->
                val packageName = info.activityInfo?.packageName ?: return@mapNotNull null
                if (packageName == context.packageName) return@mapNotNull null
                val label = info.loadLabel(pm).toString().trim().ifBlank { packageName }
                val essential = packageName in protectedPackages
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
}
