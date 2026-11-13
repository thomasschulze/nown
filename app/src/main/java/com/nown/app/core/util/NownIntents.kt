package com.nown.app.core.util

import android.content.Context
import android.content.Intent

/**
 * Intent that opens Nown's main screen through its launcher entry. Services and
 * the NFC entry point use it instead of naming MainActivity, so they do not
 * depend on the app layer.
 */
fun Context.mainScreenIntent(): Intent =
    packageManager.getLaunchIntentForPackage(packageName)
        ?: Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(packageName)
