package com.nown.app.domain.model

import androidx.compose.ui.graphics.ImageBitmap

data class FocusStats(val sessions: Int, val totalFocusMillis: Long, val blockedAttempts: Int)

data class LaunchableApp(
    val label: String,
    val packageName: String,
    val isEssential: Boolean = false,
    val iconBitmap: ImageBitmap? = null,
)
