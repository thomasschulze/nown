package com.nown.app.domain.model

import androidx.compose.ui.graphics.ImageBitmap

data class FocusStats(
    val sessions: Int,
    val totalFocusMillis: Long,
    val blockedAttempts: Int,
)

data class FocusSession(
    val startMillis: Long,
    val endMillis: Long,
) {
    val durationMillis: Long get() = (endMillis - startMillis).coerceAtLeast(1L)
}

data class LaunchableApp(
    val label: String,
    val packageName: String,
    val isEssential: Boolean = false,
    val iconBitmap: ImageBitmap? = null,
)

data class TagWriteResult(
    val success: Boolean,
    val message: String,
)
