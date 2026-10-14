package com.nown.app.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.nown.app.R

@Preview(name = "Nown cards", widthDp = 360)
@Preview(name = "Nown cards - large text", widthDp = 320, fontScale = 2f)
@Composable
private fun NownCardPreview() {
    NownTheme {
        Surface(color = NownBackground) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                NownCard(modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.app_detection_title), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.presence_guard_settings_desc), color = NownMuted)
                    OutlinedButton(onClick = {}) {
                        Text(stringResource(R.string.open_accessibility_settings))
                    }
                }
                NownCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = Color(0xFFFFF3E0),
                    borderColor = NownOrange,
                ) {
                    Text(
                        stringResource(R.string.session_permission_warning_nfc_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = NownOrange,
                    )
                    Text(stringResource(R.string.session_permission_warning_nfc), color = NownInk)
                }
                NownCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(20.dp),
                ) {
                    Text(stringResource(R.string.need_stop_early), style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = {}, modifier = Modifier.align(Alignment.End)) {
                        Text(stringResource(R.string.emergency_exit_link))
                    }
                }
            }
        }
    }
}
