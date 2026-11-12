package com.nown.app.core.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/** Colors of a [NownCard]. Create instances through [NownCardDefaults]. */
@Immutable
class NownCardColors internal constructor(
    val containerColor: Color,
    val contentColor: Color,
    val borderColor: Color,
)

/** Design tokens and color variants for [NownCard]. */
object NownCardDefaults {
    val Shape: Shape = RoundedCornerShape(14.dp)
    val BorderWidth = 1.dp
    val ContentPadding = PaddingValues(18.dp)

    /** Neutral card on the paper surface. */
    fun colors(
        containerColor: Color = NownSurface,
        contentColor: Color = NownInk,
        borderColor: Color = NownBorder,
    ): NownCardColors = NownCardColors(containerColor, contentColor, borderColor)

    /** Attention card for degraded protection, e.g. missing permissions during a session. */
    fun warningColors(): NownCardColors = colors(
        containerColor = NownWarningSurface,
        borderColor = NownOrange,
    )
}

/**
 * Shared Nown card surface for screen or dialog content.
 *
 * Owns the border, corners and default content spacing. Callers supply content
 * and actions, control the outer size with [modifier], and choose a color variant
 * from [NownCardDefaults]. Text inherits [NownCardColors.contentColor] unless it
 * sets its own color. The card itself is not clickable.
 */
@Composable
fun NownCard(
    modifier: Modifier = Modifier,
    colors: NownCardColors = NownCardDefaults.colors(),
    contentPadding: PaddingValues = NownCardDefaults.ContentPadding,
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(NownSpacing.HeadingToBody),
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier,
        shape = NownCardDefaults.Shape,
        colors = CardDefaults.cardColors(
            containerColor = colors.containerColor,
            contentColor = colors.contentColor,
        ),
        border = BorderStroke(NownCardDefaults.BorderWidth, colors.borderColor),
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            verticalArrangement = verticalArrangement,
            content = content,
        )
    }
}
