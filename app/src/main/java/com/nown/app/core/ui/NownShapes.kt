package com.nown.app.core.ui

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * Corner shapes used across Nown. Pick by role, not by radius, so the visual
 * language can change in one place. Material components keep their theme
 * defaults unless a role below applies.
 */
object NownShapes {
    /** Thin decorative accents such as the onboarding step bar. */
    val Accent: Shape = RoundedCornerShape(2.dp)

    /** Small status labels inside cards. */
    val Badge: Shape = RoundedCornerShape(6.dp)

    /** Prominent buttons and app icon tiles. */
    val Control: Shape = RoundedCornerShape(12.dp)

    /** Card surfaces, see [NownCard]. */
    val Card: Shape = RoundedCornerShape(14.dp)

    /** Text input fields. */
    val Field: Shape = RoundedCornerShape(16.dp)

    /** Fully rounded chips, secondary buttons and inline labels. */
    val Pill: Shape = RoundedCornerShape(percent = 50)

    /** Status dots. */
    val Dot: Shape = CircleShape
}
