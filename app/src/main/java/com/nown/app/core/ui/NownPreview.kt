package com.nown.app.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/**
 * Renders a component at a typical phone width and at a narrow width with the
 * largest font scale, where wrapping and clipping problems show up first.
 */
@Preview(name = "Default", widthDp = 360)
@Preview(name = "Large text", widthDp = 320, fontScale = 2f)
// Established name (CLAUDE.md, /new-screen); Compose Rules would want a Preview prefix.
@Suppress("ktlint:compose:preview-annotation-naming")
annotation class NownComponentPreviews

/** Theme, paper background and screen gutter for component previews. */
@Composable
fun NownPreviewSurface(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    NownTheme {
        Surface(modifier = modifier, color = NownBackground) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                content = content,
            )
        }
    }
}
