package com.nown.app.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nown.app.R
import com.nown.app.core.ui.NownCard
import com.nown.app.core.ui.NownComponentPreviews
import com.nown.app.core.ui.NownMuted
import com.nown.app.core.ui.NownOrange
import com.nown.app.core.ui.NownPreviewSurface
import com.nown.app.core.ui.NownShapes
import com.nown.app.core.ui.NownSuccess
import com.nown.app.core.ui.NownSuccessContainer
import com.nown.app.core.ui.NownWarmAmber
import com.nown.app.core.ui.NownWarningContainer

/** Settings card with a title, a readiness pill, supporting copy and caller-supplied actions. */
@Composable
fun SetupStatusCard(
    title: String,
    status: String,
    good: Boolean,
    supporting: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    NownCard(modifier = modifier.fillMaxWidth()) {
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

@Composable
private fun StatusPill(text: String, good: Boolean) {
    Surface(
        color = if (good) NownSuccessContainer else NownWarningContainer,
        shape = NownShapes.Badge,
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

@Composable
fun ProFeaturesCard(modifier: Modifier = Modifier) {
    NownCard(modifier = modifier.fillMaxWidth()) {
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

@NownComponentPreviews
@Composable
private fun SetupStatusCardPreview() {
    NownPreviewSurface {
        SetupStatusCard(
            title = stringResource(R.string.app_detection_title),
            status = stringResource(R.string.permission_enabled),
            good = true,
            supporting = stringResource(R.string.presence_guard_settings_desc),
        ) {
            OutlinedButton(onClick = {}) { Text(stringResource(R.string.open_accessibility_settings)) }
        }
        SetupStatusCard(
            title = stringResource(R.string.usage_access_title),
            status = stringResource(R.string.action_needed),
            good = false,
            supporting = stringResource(R.string.usage_access_supporting),
        ) {
            OutlinedButton(onClick = {}) { Text(stringResource(R.string.enable_usage_access)) }
        }
        ProFeaturesCard()
    }
}
