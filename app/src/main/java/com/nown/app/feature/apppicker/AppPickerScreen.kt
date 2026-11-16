package com.nown.app.feature.apppicker

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nown.app.R
import com.nown.app.core.ui.NownBackground
import com.nown.app.core.ui.NownBorder
import com.nown.app.core.ui.NownInk
import com.nown.app.core.ui.NownMuted
import com.nown.app.core.ui.NownOrange
import com.nown.app.core.ui.NownShapes
import com.nown.app.core.ui.NownSpacing
import com.nown.app.core.ui.NownSuccess
import com.nown.app.core.ui.NownSurfaceHigh
import com.nown.app.core.ui.NownWarmAmber

/** [apps] is null while the installed apps are still being loaded. */
@Composable
fun AppPickerScreen(
    apps: List<AppPickerItem>?,
    initialSelected: Set<String>,
    onBack: () -> Unit,
    onSelectionChange: (Set<String>) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selected by remember(initialSelected) { mutableStateOf(initialSelected) }
    var search by remember { mutableStateOf("") }
    val filtered = remember(apps, search) {
        if (apps == null || search.isBlank()) {
            apps.orEmpty()
        } else {
            apps.filter {
                it.app.label.contains(search, ignoreCase = true) ||
                    it.app.packageName.contains(search, ignoreCase = true)
            }
        }
    }

    Scaffold(modifier = modifier, containerColor = NownBackground) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(NownSpacing.HeadingToBody)) {
                    Text(
                        stringResource(R.string.choose_apps_button),
                        style = MaterialTheme.typography.headlineSmall,
                        color = NownInk,
                    )
                    Text(
                        stringResource(R.string.picker_subtitle),
                        color = NownMuted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        stringResource(R.string.selected_count_fmt, selected.size),
                        color = NownWarmAmber,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                IconButton(onClick = onBack) {
                    Icon(
                        painter = painterResource(R.drawable.ic_nown_check),
                        contentDescription = stringResource(R.string.done_button),
                        tint = NownInk,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.search_apps_label)) },
                singleLine = true,
            )
            Spacer(Modifier.height(10.dp))
            if (apps == null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(filtered, key = { it.app.packageName }) { item ->
                        val app = item.app
                        AppPickerRow(
                            item = item,
                            checked = selected.contains(app.packageName),
                            onToggle = {
                                selected = if (selected.contains(app.packageName)) {
                                    selected - app.packageName
                                } else {
                                    selected + app.packageName
                                }
                                onSelectionChange(selected)
                            },
                        )
                        HorizontalDivider(color = NownBorder.copy(alpha = .7f))
                    }
                }
            }
        }
    }
}

@Composable
fun AppPickerRow(item: AppPickerItem, checked: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val app = item.app
    val icon = item.icon
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = !app.isEssential, onClick = onToggle)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = NownShapes.Control,
            color = if (app.isEssential) {
                NownSuccess.copy(alpha = .12f)
            } else if (checked) {
                NownOrange.copy(alpha = .18f)
            } else {
                NownSurfaceHigh
            },
            modifier = Modifier.size(42.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (icon != null) {
                    Image(
                        bitmap = icon,
                        contentDescription = app.label,
                        modifier = Modifier.size(28.dp),
                    )
                } else {
                    Text(
                        app.label.take(1).uppercase(),
                        fontWeight = FontWeight.Black,
                        color = if (app.isEssential) {
                            NownSuccess
                        } else if (checked) {
                            NownWarmAmber
                        } else {
                            NownInk
                        },
                    )
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(app.label, fontWeight = FontWeight.SemiBold)
                if (app.isEssential) {
                    Spacer(Modifier.width(8.dp))
                    Surface(color = NownSuccess.copy(alpha = .12f), shape = NownShapes.Pill) {
                        Text(
                            stringResource(R.string.always_allowed_badge),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            color = NownSuccess,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            if (app.isEssential) {
                Text(
                    stringResource(R.string.picker_essential_note),
                    color = NownMuted,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        if (!app.isEssential) {
            Checkbox(checked = checked, onCheckedChange = { onToggle() })
        }
    }
}
