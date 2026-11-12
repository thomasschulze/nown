package com.nown.app.feature.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nown.app.R
import com.nown.app.core.ui.NownBackground
import com.nown.app.core.ui.NownBrandHeader
import com.nown.app.core.ui.NownInk
import com.nown.app.core.ui.NownPrimaryButton
import com.nown.app.core.ui.NownMuted
import com.nown.app.core.ui.NownSpacing
import com.nown.app.domain.model.FocusStats

data class DashboardUiState(
    val durationMinutes: Int,
    val selectedCount: Int,
    val hasNfcTag: Boolean,
    val tagDisplayId: String?,
    val nfcEnabled: Boolean = true,
    val accessibilityEnabled: Boolean,
    val usageAccessGranted: Boolean,
    val isXiaomiFamily: Boolean = false,
    val isIgnoringBattery: Boolean = true,
    val hyperOsAutostartConfirmed: Boolean = false,
    val stats: FocusStats,
    val appVersion: String,
)

@Composable
fun DashboardScreen(
    state: DashboardUiState,
    onOpenSettings: () -> Unit,
    onDurationChanged: (Int) -> Unit,
    onChooseApps: () -> Unit,
    onStartFocus: () -> Unit,
) {
    Scaffold(containerColor = NownBackground) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 24.dp, top = 22.dp, end = 24.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item {
                NownBrandHeader(modifier = Modifier.fillMaxWidth()) {
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            painter = painterResource(R.drawable.ic_nown_settings),
                            contentDescription = stringResource(R.string.settings_button),
                            tint = NownInk,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
            item {
                Text(
                    stringResource(R.string.dashboard_headline),
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(NownSpacing.HeadingToBody))
                Text(
                    stringResource(R.string.dashboard_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = NownMuted,
                )
            }
            item { StatsStrip(state.stats) }
            item {
                FocusSetupCard(
                    durationMinutes = state.durationMinutes,
                    onDurationChanged = onDurationChanged,
                    selectedCount = state.selectedCount,
                    onChooseApps = onChooseApps,
                )
            }
            item {
                NownPrimaryButton(
                    text = stringResource(R.string.start_focus_fmt),
                    onClick = onStartFocus,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                DashboardStatusRow(
                    hasNfcTag = state.hasNfcTag,
                    tagDisplayId = state.tagDisplayId,
                    nfcEnabled = state.nfcEnabled,
                    accessibilityEnabled = state.accessibilityEnabled,
                    usageAccessGranted = state.usageAccessGranted,
                    isXiaomiFamily = state.isXiaomiFamily,
                    isIgnoringBattery = state.isIgnoringBattery,
                    hyperOsAutostartConfirmed = state.hyperOsAutostartConfirmed,
                    onOpenSettings = onOpenSettings,
                )
            }
            if (state.appVersion.isNotBlank()) {
                item {
                    Text(
                        text = stringResource(R.string.app_version_fmt, state.appVersion),
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.bodySmall,
                        color = NownMuted,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
