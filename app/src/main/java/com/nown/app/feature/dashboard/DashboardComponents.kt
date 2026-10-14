package com.nown.app.feature.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nown.app.R
import com.nown.app.core.ui.NownBorder
import com.nown.app.core.ui.NownInk
import com.nown.app.core.ui.NownMuted
import com.nown.app.core.ui.NownOrange
import com.nown.app.core.ui.NownSuccess
import com.nown.app.core.ui.NownSurface
import com.nown.app.core.ui.NownWarmAmber
import com.nown.app.core.ui.NownSpacing
import com.nown.app.core.util.formatFocusTotal
import com.nown.app.domain.model.FocusStats

@Composable
fun BrandHeader(onOpenSettings: (() -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(R.drawable.nown_logo),
                contentDescription = null,
                modifier = Modifier.size(32.dp),
                contentScale = ContentScale.Fit,
            )
            Text(
                text = stringResource(R.string.app_name),
                modifier = Modifier.padding(start = 9.dp),
                style = MaterialTheme.typography.titleMedium,
                color = NownInk,
            )
        }
        if (onOpenSettings != null) {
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
}

@Composable
fun DashboardStatusRow(
    unusedAppRestrictionsReady: Boolean,
    hasNfcTag: Boolean,
    tagDisplayId: String?,
    nfcEnabled: Boolean,
    accessibilityEnabled: Boolean,
    usageAccessGranted: Boolean,
    isXiaomiFamily: Boolean,
    isIgnoringBattery: Boolean,
    hyperOsAutostartConfirmed: Boolean,
    onOpenSettings: () -> Unit,
) {
    val puckGood = hasNfcTag && nfcEnabled
    val puckStatusValue = when {
        !nfcEnabled -> stringResource(R.string.nfc_disabled)
        hasNfcTag -> tagDisplayId?.let { stringResource(R.string.puck_paired_fmt, it) } ?: stringResource(R.string.detection_ready)
        else -> stringResource(R.string.puck_not_paired)
    }

    val permissionsGood = unusedAppRestrictionsReady && accessibilityEnabled && usageAccessGranted &&
        (!isXiaomiFamily || (isIgnoringBattery && hyperOsAutostartConfirmed))
    val permissionsStatusValue = if (permissionsGood) {
        stringResource(R.string.detection_ready)
    } else {
        stringResource(R.string.action_needed)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        HorizontalDivider(color = NownBorder.copy(alpha = 0.75f))
        MinimalStatusLine(
            title = stringResource(R.string.dashboard_puck_short),
            value = puckStatusValue,
            good = puckGood,
            onClick = onOpenSettings,
        )
        HorizontalDivider(color = NownBorder.copy(alpha = 0.75f))
        MinimalStatusLine(
            title = stringResource(R.string.dashboard_permissions_short),
            value = permissionsStatusValue,
            good = permissionsGood,
            onClick = onOpenSettings,
        )
        HorizontalDivider(color = NownBorder.copy(alpha = 0.75f))
    }
}

@Composable
private fun MinimalStatusLine(
    title: String,
    value: String,
    good: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = NownInk,
            modifier = Modifier.weight(1f),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(if (good) NownSuccess else NownOrange, CircleShape),
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                color = NownMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text("›", style = MaterialTheme.typography.titleMedium, color = NownMuted)
        }
    }
}

@Composable
private fun DashboardSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = NownWarmAmber,
        letterSpacing = 1.6.sp,
    )
}

@Composable
fun StatsStrip(stats: FocusStats) {
    Column(verticalArrangement = Arrangement.spacedBy(NownSpacing.EyebrowToHeading)) {
        DashboardSectionLabel(stringResource(R.string.dashboard_stats_eyebrow))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            MiniStat(
                label = stringResource(R.string.focus_stat_label),
                value = formatFocusTotal(stats.totalFocusMillis),
                modifier = Modifier.weight(1f),
            )
            VerticalHairline()
            MiniStat(
                label = stringResource(R.string.sessions_stat_label),
                value = stats.sessions.toString(),
                modifier = Modifier.weight(1f),
            )
            VerticalHairline()
            MiniStat(
                label = stringResource(R.string.blocked_stat_label),
                value = stats.blockedAttempts.toString(),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun VerticalHairline() {
    Box(
        modifier = Modifier
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .width(1.dp)
            .height(44.dp)
            .background(NownBorder.copy(alpha = 0.9f)),
    )
}

@Composable
fun MiniStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(value, style = MaterialTheme.typography.headlineSmall, color = NownInk)
        Text(label, color = NownMuted, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
fun SetupStatusCard(
    title: String,
    status: String,
    good: Boolean,
    supporting: String,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = NownSurface),
        border = BorderStroke(1.dp, NownBorder),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(NownSpacing.HeadingToBody)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                StatusPill(status, good)
            }
            Text(supporting, color = NownMuted, style = MaterialTheme.typography.bodySmall)
            content()
        }
    }
}

@Composable
fun StatusPill(text: String, good: Boolean) {
    Surface(
        color = if (good) Color(0xFFE3EDE4) else Color(0xFFF2E5D9),
        shape = RoundedCornerShape(6.dp),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            color = if (good) NownSuccess else NownOrange,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusSetupCard(
    durationMinutes: Int,
    onDurationChanged: (Int) -> Unit,
    selectedCount: Int,
    onChooseApps: () -> Unit,
) {
    var customText by remember(durationMinutes) { mutableStateOf(durationMinutes.toString()) }
    val presets = listOf(
        Pair(stringResource(R.string.preset_15_min), 15),
        Pair(stringResource(R.string.preset_45_min), 45),
        Pair(stringResource(R.string.preset_1_hour), 60),
        Pair(stringResource(R.string.preset_2_hours), 120),
        Pair(stringResource(R.string.preset_8_hours), 480),
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(NownSpacing.Section),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(NownSpacing.EyebrowToHeading)) {
            DashboardSectionLabel(stringResource(R.string.dashboard_session_eyebrow))
            Text(stringResource(R.string.focus_presets_title), style = MaterialTheme.typography.titleLarge)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            presets.forEach { (title, minutes) ->
                FilterChip(
                    selected = durationMinutes == minutes,
                    onClick = {
                        onDurationChanged(minutes)
                        customText = minutes.toString()
                    },
                    label = { Text(title) },
                    shape = RoundedCornerShape(50),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = Color.White.copy(alpha = 0.28f),
                        labelColor = NownInk,
                        selectedContainerColor = Color.White.copy(alpha = 0.58f),
                        selectedLabelColor = NownInk,
                    ),
                )
            }
        }

        OutlinedTextField(
            value = customText,
            onValueChange = { input ->
                customText = input.filter(Char::isDigit).take(5)
                customText.toIntOrNull()?.coerceIn(1, 10_080)?.let(onDurationChanged)
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.custom_duration_label)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(16.dp),
            singleLine = true,
        )

        HorizontalDivider(color = NownBorder.copy(alpha = 0.75f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(NownSpacing.HeadingToBody)) {
                DashboardSectionLabel(stringResource(R.string.blocked_apps_title))
                Text(
                    stringResource(R.string.selected_count_fmt, selectedCount),
                    color = NownMuted,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            OutlinedButton(
                onClick = onChooseApps,
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, NownBorder),
            ) {
                Text(stringResource(R.string.choose_apps_button))
            }
        }
    }
}

@Composable
fun ProFeaturesCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = NownSurface),
        border = BorderStroke(1.dp, NownBorder),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(NownSpacing.HeadingToBody)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.automation_schedules_title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.pro_badge), color = NownWarmAmber, style = MaterialTheme.typography.labelSmall)
            }
            Text(stringResource(R.string.pro_supporting), color = NownMuted, style = MaterialTheme.typography.bodySmall)
        }
    }
}
