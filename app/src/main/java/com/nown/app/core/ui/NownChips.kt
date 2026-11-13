package com.nown.app.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Single-choice chip, e.g. one of several session duration presets. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NownChoiceChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text) },
        modifier = modifier,
        shape = NownShapes.Pill,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = NownChipContainer,
            labelColor = NownInk,
            selectedContainerColor = NownChipSelectedContainer,
            selectedLabelColor = NownInk,
        ),
    )
}

@NownComponentPreviews
@Composable
private fun NownChoiceChipPreview() {
    NownPreviewSurface {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NownChoiceChip(text = "15 min", selected = false, onClick = {})
            NownChoiceChip(text = "1 hour", selected = true, onClick = {})
        }
    }
}
