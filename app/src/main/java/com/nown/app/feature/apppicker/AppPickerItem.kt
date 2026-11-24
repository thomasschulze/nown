package com.nown.app.feature.apppicker

import androidx.compose.ui.graphics.ImageBitmap
import com.nown.app.domain.model.LaunchableApp

/** One picker row: the app and its icon, ready to draw; without an icon the row shows the initial. */
data class AppPickerItem(val app: LaunchableApp, val icon: ImageBitmap? = null)
