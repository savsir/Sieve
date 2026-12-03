package com.savsir.sieve.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.savsir.sieve.R
import com.savsir.sieve.ui.components.ConnectedChoiceRow
import com.savsir.sieve.ui.components.SectionHeader
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** History retention and rule backup. */
@Composable
fun DataSettingsScreen(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> if (uri != null) viewModel.export(uri) }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) viewModel.import(uri) }

    SettingsPage(stringResource(R.string.settings_data_title), viewModel, onBack) { settings ->
        SectionHeader(stringResource(R.string.settings_retention_title))
        ConnectedChoiceRow(
            options = RETENTION_OPTIONS,
            selected = settings.historyRetentionDays,
            onSelect = viewModel::setRetention,
        ) { days -> days.toString() }

        SectionHeader(stringResource(R.string.settings_rules_title))
        LinkItem(
            icon = Icons.Filled.FileUpload,
            title = stringResource(R.string.settings_export),
            index = 0,
            count = 2,
            onClick = {
                val date = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
                exportLauncher.launch("sieve-rules-$date.json")
            },
        )
        LinkItem(
            icon = Icons.Filled.FileDownload,
            title = stringResource(R.string.settings_import),
            index = 1,
            count = 2,
            onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
        )
    }
}
