@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.savsir.sieve.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savsir.sieve.R
import com.savsir.sieve.service.ShizukuState
import com.savsir.sieve.ui.components.SegmentCard
import com.savsir.sieve.ui.components.SieveSwitch

/** Access to notification content that Android 15+ hides from listeners. */
@Composable
fun SensitiveAccessScreen(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val status by viewModel.sensitiveAccess.collectAsStateWithLifecycle()

    // Shizuku may be started, or the op changed over adb, while we are in the background.
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshSensitiveAccess()
        onPauseOrDispose { }
    }

    SettingsPage(stringResource(R.string.settings_sensitive_title), viewModel, onBack) { settings ->
        SectionBody(R.string.settings_sensitive_body)
        SegmentCard {
            Text(
                stringResource(
                    if (status.granted) R.string.settings_sensitive_status_granted
                    else R.string.settings_sensitive_status_hidden,
                ),
                style = MaterialTheme.typography.titleSmallEmphasized,
                color = if (status.granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = settings.shizukuAutoGrant,
                        role = Role.Switch,
                        onValueChange = viewModel::setShizukuAutoGrant,
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.settings_sensitive_auto), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        stringResource(
                            when (status.shizuku) {
                                ShizukuState.NOT_RUNNING -> R.string.settings_sensitive_shizuku_not_running
                                ShizukuState.NO_PERMISSION -> R.string.settings_sensitive_shizuku_no_permission
                                ShizukuState.READY -> R.string.settings_sensitive_shizuku_ready
                            },
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                SieveSwitch(checked = settings.shizukuAutoGrant, onCheckedChange = null)
            }
            if (!status.granted && status.shizuku != ShizukuState.NOT_RUNNING) {
                FilledTonalButton(
                    onClick = viewModel::grantSensitiveAccess,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.settings_sensitive_grant_now))
                }
            }
        }
    }
}
