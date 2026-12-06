package com.savsir.sieve.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savsir.sieve.R
import com.savsir.sieve.ui.components.ConnectedChoiceRow
import com.savsir.sieve.ui.components.SectionHeader
import com.savsir.sieve.ui.components.SegmentCard
import com.savsir.sieve.ui.components.segmentShape
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** History retention, clearing, and rule/settings backup. */
@Composable
fun DataSettingsScreen(viewModel: SettingsViewModel, onBack: () -> Unit) {
    var includeSettings by remember { mutableStateOf(true) }
    var confirmClearHistory by remember { mutableStateOf(false) }
    val pendingImport by viewModel.pendingImport.collectAsStateWithLifecycle()

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> if (uri != null) viewModel.export(uri, includeSettings) }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) viewModel.import(uri) }

    if (confirmClearHistory) {
        AlertDialog(
            onDismissRequest = { confirmClearHistory = false },
            title = { Text(stringResource(R.string.settings_clear_history_confirm_title)) },
            text = { Text(stringResource(R.string.settings_clear_history_confirm_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmClearHistory = false
                    viewModel.clearHistory()
                }) {
                    Text(stringResource(R.string.rules_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearHistory = false }) {
                    Text(stringResource(R.string.rule_time_cancel))
                }
            },
        )
    }

    if (pendingImport != null) {
        AlertDialog(
            onDismissRequest = viewModel::dismissImport,
            title = { Text(stringResource(R.string.settings_import_settings_title)) },
            text = { Text(stringResource(R.string.settings_import_settings_body)) },
            confirmButton = {
                TextButton(onClick = { viewModel.confirmImport(applySettings = true) }) {
                    Text(stringResource(R.string.settings_import_rules_and_settings))
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.confirmImport(applySettings = false) }) {
                    Text(stringResource(R.string.settings_import_rules_only))
                }
            },
        )
    }

    SettingsPage(stringResource(R.string.settings_data_title), viewModel, onBack) { settings ->
        SectionHeader(stringResource(R.string.settings_retention_title))
        ConnectedChoiceRow(
            options = RETENTION_OPTIONS,
            selected = settings.historyRetentionDays,
            onSelect = viewModel::setRetention,
        ) { days -> days.toString() }
        Spacer(Modifier.height(4.dp))
        LinkItem(
            icon = Icons.Filled.DeleteSweep,
            title = stringResource(R.string.settings_clear_history),
            body = stringResource(R.string.settings_clear_history_desc),
            index = 0,
            count = 1,
            onClick = { confirmClearHistory = true },
        )

        SectionHeader(stringResource(R.string.settings_rules_title))
        SegmentCard(shape = segmentShape(0, 3)) {
            SettingsToggleRow(
                title = R.string.settings_backup_include_settings,
                description = R.string.settings_backup_include_settings_desc,
                checked = includeSettings,
                onCheckedChange = { includeSettings = it },
            )
        }
        LinkItem(
            icon = Icons.Filled.FileUpload,
            title = stringResource(R.string.settings_export),
            index = 1,
            count = 3,
            onClick = {
                val date = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
                val prefix = if (includeSettings) "sieve-backup" else "sieve-rules"
                exportLauncher.launch("$prefix-$date.json")
            },
        )
        LinkItem(
            icon = Icons.Filled.FileDownload,
            title = stringResource(R.string.settings_import),
            index = 2,
            count = 3,
            onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
        )
    }
}
