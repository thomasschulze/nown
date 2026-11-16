package com.nown.app.domain.model

data class FocusStats(val sessions: Int, val totalFocusMillis: Long, val blockedAttempts: Int)

/** An app the user can pause. Icons are UI data and travel separately. */
data class LaunchableApp(val label: String, val packageName: String, val isEssential: Boolean = false)
